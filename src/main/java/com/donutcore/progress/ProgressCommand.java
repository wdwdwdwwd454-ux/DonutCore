package com.donutcore.progress;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

public final class ProgressCommand implements CommandExecutor {
    private final DonutCore plugin;

    public ProgressCommand(DonutCore plugin) { this.plugin = plugin; }

    private static String worthCategory(String menuCategory) {
        return switch (menuCategory) {
            case "POTIONS" -> "POTION";
            default -> menuCategory;
        };
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length > 0) {
            openCategory(player, args[0]);
            return true;
        }
        openOverview(player);
        return true;
    }

    public void openCategory(Player player, String category) {
        var m = plugin.getConfigManager().menus();
        String catUpper = category.toUpperCase(java.util.Locale.ROOT).replace('-', '_');
        String title = m.getString("PROGRESS-MENU.TITLE." + catUpper, m.getString("PROGRESS-MENU.TITLE.CROPS", "&8ᴄʀᴏᴘѕ ᴘʀᴏɢʀᴇѕѕ"));
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("progress:" + catUpper);
        Inventory inv = MenuUtil.create(holder, 54, title);

        double moneyMade = getMoneyMade(player);
        List<Integer> levels = m.getIntegerList("PROGRESS-MENU.LEVEL");
        int levelIdx = 0;
        for (int i = 0; i < levels.size(); i++) if (moneyMade >= levels.get(i)) levelIdx = i + 1;
        long next = levelIdx < levels.size() ? levels.get(levelIdx) : (levels.isEmpty() ? 0 : levels.get(levels.size() - 1));
        double pct = next <= 0 ? 100 : Math.min(100, (moneyMade / next) * 100.0);
        boolean completed = levelIdx >= levels.size();
        String btnMat = completed
                ? m.getString("PROGRESS-MENU.COMPLETED-BUTTON.MATERIAL", "LIME_STAINED_GLASS_PANE")
                : m.getString("PROGRESS-MENU.WORKING-BUTTON.MATERIAL", "YELLOW_STAINED_GLASS_PANE");
        String btnTitle = completed
                ? m.getString("PROGRESS-MENU.COMPLETED-BUTTON.TITLE", "&aᴄᴏᴍᴘʟᴇᴛᴇᴅ")
                : m.getString("PROGRESS-MENU.WORKING-BUTTON.TITLE", "&eᴡᴏʀᴋɪɴɢ");
        List<String> btnLoreTpl = m.getStringList(completed ? "PROGRESS-MENU.COMPLETED-BUTTON.LORE" : "PROGRESS-MENU.WORKING-BUTTON.LORE");
        Map<String, String> ph = new HashMap<>();
        ph.put("next_multiplier", (1.0 + levelIdx * 0.1) + "x");
        ph.put("porcentage_level", progressBar(pct));
        ph.put("porcentage", String.format(java.util.Locale.US, "%.1f", pct));
        ph.put("current_earned", plugin.formatMenuNumber(moneyMade));
        ph.put("next_goal", plugin.formatMenuNumber(next));

        String worthCat = worthCategory(catUpper);
        ConfigurationSection items = plugin.getConfigManager().worth().getConfigurationSection("TYPE." + worthCat);
        int slot = 0;
        if (items != null) {
            for (String matName : items.getKeys(false)) {
                if (slot >= 45) break;
                Material mat = Material.matchMaterial(matName);
                if (mat == null) continue;
                double unit = items.getDouble(matName, 0);
                List<String> lore = new ArrayList<>();
                lore.add(TextUtil.color("&7Worth: &#6BF18D$" + plugin.getEconomyManager().format(unit)));
                lore.add("");
                for (String l : btnLoreTpl) lore.add(l);
                ItemStack is = ItemUtil.build(btnMat, btnTitle, lore, ph);
                is.setAmount(1);
                inv.setItem(slot, is);
                slot++;
            }
        }

        for (int i = slot; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null || inv.getItem(i).getType() == Material.AIR) {
                inv.setItem(i, ItemUtil.build("BLACK_STAINED_GLASS_PANE", " ", java.util.List.of(), Map.of()));
            }
        }

        int backSlot = 49;
        inv.setItem(backSlot, ItemUtil.build("ARROW", "&7ʙᴀᴄᴋ", java.util.List.of("&fBack to sell menu"), Map.of()));
        holder.actions().put(backSlot, "BACK_SELL");
        player.openInventory(inv);
    }

    private void openOverview(Player player) {
        var m = plugin.getConfigManager().menus();
        ConfigurationSection types = m.getConfigurationSection("PROGRESS-MENU.TYPE-BUTTON.TITLE");
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("progress");
        Inventory inv = MenuUtil.create(holder, 54, m.getString("PROGRESS-MENU.TITLE.CROPS", "&8Progress"));
        int slot = 10;
        double moneyMade = getMoneyMade(player);
        List<Integer> levels = m.getIntegerList("PROGRESS-MENU.LEVEL");
        if (types != null) {
            for (String key : types.getKeys(false)) {
                String title = m.getString("PROGRESS-MENU.TYPE-BUTTON.TITLE." + key, key);
                String mat = m.getString("PROGRESS-MENU.TYPE-BUTTON.MATERIAL." + key, "PAPER");
                List<String> loreTpl = m.getStringList("PROGRESS-MENU.TYPE-BUTTON.LORE." + key);
                int levelIdx = 0;
                for (int i = 0; i < levels.size(); i++) if (moneyMade >= levels.get(i)) levelIdx = i + 1;
                long next = levelIdx < levels.size() ? levels.get(levelIdx) : (levels.isEmpty() ? 0 : levels.get(levels.size() - 1));
                double pct = next <= 0 ? 100 : Math.min(100, (moneyMade / next) * 100.0);
                Map<String, String> ph = new HashMap<>();
                ph.put("next_multiplier", (1.0 + levelIdx * 0.1) + "x");
                ph.put("porcentage_level", progressBar(pct));
                ph.put("porcentage", String.format(java.util.Locale.US, "%.1f", pct));
                ph.put("current_earned", plugin.formatMenuNumber(moneyMade));
                ph.put("next_goal", plugin.formatMenuNumber(next));
                List<String> lore = new ArrayList<>();
                for (String l : loreTpl) lore.add(l);
                lore.add("");
                lore.add("&7Progress: " + progressBar(pct) + " &f" + String.format(java.util.Locale.US, "%.1f", pct) + "%");
                lore.add("&7" + plugin.formatMenuNumber(moneyMade) + "/" + plugin.formatMenuNumber(next));
                if (slot < inv.getSize()) inv.setItem(slot, ItemUtil.build(mat, title, lore, ph));
                holder.actions().put(slot, "PROGRESS:" + key);
                slot += (slot % 9 == 7) ? 3 : 1;
                if (slot >= 44) break;
            }
        }
        player.openInventory(inv);
    }

    private double getMoneyMade(Player p) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT moneyMade FROM profiles WHERE uuid=?")) {
            ps.setString(1, p.getUniqueId().toString());
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getDouble(1); }
        } catch (Exception ignored) {}
        return 0;
    }

    private String progressBar(double pct) {
        int filled = (int) Math.round(Math.max(0, Math.min(100, pct)) / 10.0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) sb.append(i < filled ? "&#6BF18D■" : "&7■");
        return sb.toString();
    }
}