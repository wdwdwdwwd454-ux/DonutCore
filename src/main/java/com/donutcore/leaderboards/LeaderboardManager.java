package com.donutcore.leaderboards;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

public final class LeaderboardManager {
    private final DonutCore plugin;
    public LeaderboardManager(DonutCore plugin) { this.plugin = plugin; }

    public void openType(Player player, String buttonKey) {
        FileConfiguration m = plugin.getConfigManager().menus();
        String type = m.getString("LEADERBOARDS-MENU.BUTTONS." + buttonKey + ".TYPE", "");
        if (type == null || type.isBlank()) {

            ConfigurationSection buttons = m.getConfigurationSection("LEADERBOARDS-MENU.BUTTONS");
            if (buttons != null && buttons.contains(buttonKey + ".TYPE")) type = buttons.getString(buttonKey + ".TYPE");
        }
        if (type == null || type.isBlank()) return;
        String column = mapColumn(type);
        String typeName = m.getString("LEADERBOARDS-MENU.TYPE-NAMES." + type, type);
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("leaderboard:" + type);
        String title = m.getString("LEADERBOARDS-MENU.TYPE-MENU.TITLE", "&8{type}").replace("{type}", typeName);
        Inventory inv = MenuUtil.create(holder, m.getInt("LEADERBOARDS-MENU.TYPE-MENU.SIZE", 54), title);
        String sql = "SELECT username, uuid, " + column + " as val FROM profiles ORDER BY COALESCE(" + column + ",0) DESC LIMIT 45";
        int slot = 0;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int pos = 1;
            while (rs.next() && slot < 45) {
                String name = rs.getString("username");
                String uuid = rs.getString("uuid");
                double val = rs.getDouble("val");
                if (name == null) name = "Unknown";
                OfflinePlayer op = uuid != null ? Bukkit.getOfflinePlayer(UUID.fromString(uuid)) : Bukkit.getOfflinePlayer(name);
                Map<String,String> ph = new HashMap<>();
                ph.put("player", name);
                ph.put("type", typeName);
                ph.put("value", formatValue(type, val));
                ph.put("position", String.valueOf(pos));
                inv.setItem(slot++, ItemUtil.playerHead(op,
                        m.getString("LEADERBOARDS-MENU.TYPE-MENU.BUTTON.DISPLAY-NAME", "&#6BF18D{player}"),
                        List.of(m.getString("LEADERBOARDS-MENU.TYPE-MENU.BUTTON.LORE", "&f{type}: &7{value}")), ph));
                pos++;
            }
        } catch (Exception e) {
            plugin.getLogger().fine("Leaderboard query failed for " + type + ": " + e.getMessage());
        }
        inv.setItem(45, ItemUtil.build("ARROW", "&fʙᴀᴄᴋ", List.of("&fReturn to leaderboards"), Map.of()));
        holder.actions().put(45, "BACK");
        inv.setItem(53, ItemUtil.build("ARROW", "&fɴᴇxᴛ", List.of("&fNext leaderboard"), Map.of()));
        holder.actions().put(53, "NEXT");
        player.openInventory(inv);
    }

    private static final List<String> TYPE_ORDER = List.of(
            "money", "moneySpent", "moneyMade", "kills", "deaths", "playtime",
            "blocksPlaced", "blocksBroken", "mobsKilled", "killStreak", "highestKillStreak", "shards");

    public void openNext(Player player, String currentType) {
        int idx = TYPE_ORDER.indexOf(currentType);
        if (idx < 0) idx = 0;
        String next = TYPE_ORDER.get((idx + 1) % TYPE_ORDER.size());
        openType(player, next);
    }

    private String mapColumn(String type) {
        return switch (type) {
            case "moneySpent" -> "moneySpent";
            case "moneyMade" -> "moneyMade";
            case "blocksPlaced" -> "blocksPlaced";
            case "blocksBroken" -> "blocksBroken";
            case "mobsKilled" -> "mobsKilled";
            case "killStreak" -> "killStreak";
            case "highestKillStreak" -> "highestKillStreak";
            case "shards" -> "shards";
            case "kills" -> "kills";
            case "deaths" -> "deaths";
            case "playtime" -> "playtime";
            default -> "money";
        };
    }

    private String formatValue(String type, double val) {
        if (type.equals("money") || type.equals("moneySpent") || type.equals("moneyMade")) return plugin.formatMenuNumber(val);
        if (val == (long) val) return String.valueOf((long) val);
        return String.valueOf(val);
    }
}
