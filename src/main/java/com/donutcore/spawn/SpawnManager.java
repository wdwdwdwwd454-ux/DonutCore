package com.donutcore.spawn;

import com.donutcore.DonutCore;
import com.donutcore.utils.LocationUtil;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

public final class SpawnManager implements CommandExecutor {
    private final DonutCore plugin;
    private final Random random = new Random();

    public SpawnManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public void openSpawnMenu(Player player) {
        openAreaMenu(player, "spawn", "SPAWN-MENU");
    }

    public void openAfkMenu(Player player) {
        openAreaMenu(player, "afk", "AFK-MENU");
    }

    private void openAreaMenu(Player player, String id, String path) {
        var m = plugin.getConfigManager().menus();
        var holder = new com.donutcore.menus.MenuManager.MenuHolder(id);
        var inv = com.donutcore.utils.MenuUtil.create(holder, m.getInt(path + ".SIZE", 54), m.getString(path + ".TITLE", "&8Menu"));
        ConfigurationSection areas = m.getConfigurationSection(path + ".AREAS");
        if (areas != null) {
            for (String key : areas.getKeys(false)) {
                String ap = path + ".AREAS." + key;
                int slot = m.getInt(ap + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                inv.setItem(slot, com.donutcore.utils.ItemUtil.build(
                        m.getString(ap + ".MATERIAL", "ITEM_FRAME"),
                        m.getString(ap + ".DISPLAY-NAME", key),
                        m.getStringList(ap + ".LORE"),
                        java.util.Map.of("players", "0")));
                holder.actions().put(slot, "AREA:" + key);
            }
        }
        String rp = path + ".RANDOM-BUTTON";
        int rslot = m.getInt(rp + ".SLOT", 49);
        if (rslot >= 0 && rslot < inv.getSize()) {
            inv.setItem(rslot, com.donutcore.utils.ItemUtil.build(
                    m.getString(rp + ".MATERIAL", "COMPASS"),
                    m.getString(rp + ".DISPLAY-NAME", "Random"),
                    m.getStringList(rp + ".LORE"), java.util.Map.of()));
            holder.actions().put(rslot, "RANDOM");
        }
        player.openInventory(inv);
    }

    public void teleportArea(Player player, String menuPath, String areaKey) {
        var m = plugin.getConfigManager().menus();
        String base = menuPath + ".AREAS." + areaKey;
        String locIndex = m.getString(base + ".LOCATION", "");
        String cuboidName = m.getString(base + ".CUBOID", "");
        Location target = null;
        if (locIndex != null && !locIndex.isBlank()) {
            target = LocationUtil.deserialize(plugin.getConfigManager().config().getString("LOCATIONS." + (menuPath.contains("AFK") ? "AFK" : "SPAWN") + "-" + locIndex, ""));
        }
        if (target == null) {
            target = teleportToConfigured(player, menuPath.contains("AFK") ? "AFK-LOCATION" : "SPAWN-LOCATION", false);
        }
        if (target != null) {
            if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, target, menuPath.contains("AFK") ? "AFK" : "SPAWN");
            else { player.teleport(target); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); }
        }
    }

    public Location teleportToConfigured(Player player, String key, boolean doTeleport) {
        var cfg = plugin.getConfigManager().config();
        String locStr = cfg.getString("LOCATIONS." + key, "");
        Location loc = LocationUtil.deserialize(locStr);
        if (loc == null || loc.getWorld() == null) {
            World w = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
            if (w != null) loc = w.getSpawnLocation();
        }
        if (doTeleport && loc != null) {
            if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, loc, key.startsWith("AFK") ? "AFK" : "SPAWN");
            else { player.teleport(loc); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); }
        }
        return loc;
    }

    public void teleportToConfigured(Player player, String key) { teleportToConfigured(player, key, true); }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        String name = command.getName().toLowerCase();
        if (name.equals("spawn")) {
            if (!plugin.getConfigManager().config().getBoolean("COMMANDS.SPAWN", true)) {
                player.sendMessage(TextUtil.color("&cThis command is disabled.")); return true;
            }
            if (plugin.getConfigManager().config().getBoolean("SETTINGS.SPAWN-MENU", true)) openSpawnMenu(player);
            else teleportToConfigured(player, "SPAWN-LOCATION");
            return true;
        }
        if (name.equals("afk")) {
            if (!plugin.getConfigManager().config().getBoolean("COMMANDS.AFK", true)) {
                player.sendMessage(TextUtil.color("&cThis command is disabled.")); return true;
            }
            if (plugin.getConfigManager().config().getBoolean("SETTINGS.AFK-MENU", true)) openAfkMenu(player);
            else teleportToConfigured(player, "AFK-LOCATION");
            return true;
        }
        return false;
    }
}
