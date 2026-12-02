package com.donutcore.billford;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class BillfordManager {
    private final DonutCore plugin;
    public BillfordManager(DonutCore plugin) { this.plugin = plugin; }

    private List<Integer> tradeIds() {
        FileConfiguration b = plugin.getConfigManager().billford();
        ConfigurationSection sec = b.getConfigurationSection("BILLFORD");
        if (sec == null) return List.of();
        List<Integer> ids = new ArrayList<>();
        for (String k : sec.getKeys(false)) {
            try { ids.add(Integer.parseInt(k)); } catch (NumberFormatException ignored) {}
        }
        Collections.sort(ids);
        return ids;
    }

    private int currentId() {
        FileConfiguration b = plugin.getConfigManager().billford();
        List<Integer> ids = tradeIds();
        if (ids.isEmpty()) return b.getInt("CURRENT", 1);
        int base = b.getInt("CURRENT", ids.get(0));
        if (!b.getBoolean("COUNTDOWN.ENABLED", true)) {
            return ids.contains(base) ? base : ids.get(0);
        }
        LocalDateTime start = parseStart(b.getString("COUNTDOWN.START_DATE", ""));
        int intervalDays = Math.max(1, b.getInt("COUNTDOWN.INTERVAL_DAYS", 3));
        if (start == null) return ids.contains(base) ? base : ids.get(0);
        long days = Duration.between(start, LocalDateTime.now()).toDays();
        if (days < 0) days = 0;
        int baseIndex = Math.max(0, ids.indexOf(base));
        if (baseIndex < 0) baseIndex = 0;
        int rotations = (int) (days / intervalDays);
        int idx = (baseIndex + rotations) % ids.size();
        return ids.get(idx);
    }

    public String getCountdown() {
        FileConfiguration b = plugin.getConfigManager().billford();
        if (!b.getBoolean("COUNTDOWN.ENABLED", true)) return "N/A";
        LocalDateTime start = parseStart(b.getString("COUNTDOWN.START_DATE", ""));
        int intervalDays = Math.max(1, b.getInt("COUNTDOWN.INTERVAL_DAYS", 3));
        if (start == null) return "N/A";
        LocalDateTime now = LocalDateTime.now();
        long elapsed = Duration.between(start, now).getSeconds();
        if (elapsed < 0) elapsed = 0;
        long intervalSec = intervalDays * 86400L;
        long rem = intervalSec - (elapsed % intervalSec);
        return formatSeconds(rem);
    }

    private String formatSeconds(long seconds) {
        if (seconds <= 0) return "0s";
        long d = seconds / 86400; long h = (seconds % 86400) / 3600; long m = (seconds % 3600) / 60; long s = seconds % 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }

    private LocalDateTime parseStart(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        List<DateTimeFormatter> fmts = List.of(
                DateTimeFormatter.ofPattern("yyyy-MM-d HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-M-d HH:mm:ss")
        );
        for (DateTimeFormatter f : fmts) {
            try { return LocalDateTime.parse(s, f); } catch (DateTimeParseException ignored) {}
        }
        try { return LocalDateTime.parse(s.replace(' ', 'T')); } catch (Exception ignored) {}
        return null;
    }

    public void open(Player player) {
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.BILLFORD", true)) {
            player.sendMessage(TextUtil.color("&cThis command is disabled.")); return;
        }
        FileConfiguration m = plugin.getConfigManager().menus();
        FileConfiguration b = plugin.getConfigManager().billford();
        String path = "BILLFORD-MENU";
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("billford");
        Inventory inv = MenuUtil.create(holder, m.getInt(path + ".SIZE", 54), m.getString(path + ".TITLE", "&8Billford"));
        int id = currentId();
        ConfigurationSection trade = b.getConfigurationSection("BILLFORD." + id);
        if (trade != null) {
            for (String key : trade.getKeys(false)) {
                if (key.equalsIgnoreCase("REWARD")) continue;
                ConfigurationSection item = trade.getConfigurationSection(key);
                if (item == null) continue;
                int slot = item.getInt("SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                String mat = item.getString("MATERIAL", "BARRIER");
                int qty = Math.max(1, item.getInt("QUANTITY", 1));
                ItemStack is = ItemUtil.build(mat, "&#6BF18D" + mat, java.util.List.of("&7Required: &f" + qty), Map.of());
                is.setAmount(qty);
                inv.setItem(slot, is);
            }
            ConfigurationSection reward = trade.getConfigurationSection("REWARD");
            if (reward != null) {
                int slot = m.getInt(path + ".TRADE-BUTTON.SLOT", 22);
                if (slot < 0 || slot >= inv.getSize()) slot = 22;
                ItemStack r = ItemUtil.build(reward.getString("MATERIAL", "EMERALD"),
                        m.getString(path + ".TRADE-BUTTON.NAME", "&#6BF18DTrade"),
                        m.getStringList(path + ".TRADE-BUTTON.LORE"), Map.of());
                r.setAmount(Math.max(1, reward.getInt("QUANTITY", 1)));
                inv.setItem(slot, r);
                holder.actions().put(slot, "TRADE");
            }
        }
        int confirmSlot = 49;
        inv.setItem(confirmSlot, ItemUtil.build(m.getString(path + ".CONFIRM-TRADE-BUTTON.MATERIAL", "HOPPER"),
                m.getString(path + ".CONFIRM-TRADE-BUTTON.NAME", "&8Trade"),
                m.getStringList(path + ".CONFIRM-TRADE-BUTTON.LORE"), Map.of()));
        holder.actions().put(confirmSlot, "TRADE");

        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null || inv.getItem(i).getType() == Material.AIR) {
                inv.setItem(i, ItemUtil.build("BLACK_STAINED_GLASS_PANE", " ", java.util.List.of(), Map.of()));
            }
        }
        player.openInventory(inv);
    }

    public void tryTrade(Player player) {
        FileConfiguration b = plugin.getConfigManager().billford();
        int id = currentId();
        ConfigurationSection trade = b.getConfigurationSection("BILLFORD." + id);
        if (trade == null) { player.sendMessage(TextUtil.color("&cNo trade available.")); return; }
        for (String key : trade.getKeys(false)) {
            if (key.equalsIgnoreCase("REWARD")) continue;
            ConfigurationSection item = trade.getConfigurationSection(key);
            if (item == null) continue;
            Material mat = ItemUtil.material(item.getString("MATERIAL"), null);
            int qty = Math.max(1, item.getInt("QUANTITY", 1));
            if (mat == null || !player.getInventory().containsAtLeast(new ItemStack(mat), qty)) {
                player.sendMessage(TextUtil.color(plugin.msg("BILLFORD.REQUIRED_CONTENTS", "&cYou do not have all the required contents.")));
                return;
            }
        }
        for (String key : trade.getKeys(false)) {
            if (key.equalsIgnoreCase("REWARD")) continue;
            ConfigurationSection item = trade.getConfigurationSection(key);
            if (item == null) continue;
            Material mat = ItemUtil.material(item.getString("MATERIAL"), null);
            int qty = Math.max(1, item.getInt("QUANTITY", 1));
            if (mat != null) removeItems(player, mat, qty);
        }
        ConfigurationSection reward = trade.getConfigurationSection("REWARD");
        if (reward != null) {
            Material mat = ItemUtil.material(reward.getString("MATERIAL"), Material.EMERALD);
            int qty = Math.max(1, reward.getInt("QUANTITY", 1));
            var left = player.getInventory().addItem(new ItemStack(mat, qty));
            if (!left.isEmpty()) {
                left.values().forEach(it -> player.getWorld().dropItemNaturally(player.getLocation(), it));
                player.sendMessage(TextUtil.color(plugin.msg("BILLFORD.FULL-INVENTORY", "&cInventory full.")));
            }
        }
        player.sendMessage(TextUtil.color(plugin.msg("BILLFORD.TRADE-COMPLETED", "&#6BF18DTrade completed!")));
        player.closeInventory();
    }

    private void removeItems(Player player, Material mat, int amount) {
        int remaining = amount;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize() && remaining > 0; i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || it.getType() != mat) continue;
            int take = Math.min(remaining, it.getAmount());
            it.setAmount(it.getAmount() - take);
            if (it.getAmount() <= 0) inv.setItem(i, null);
            remaining -= take;
        }
    }
}
