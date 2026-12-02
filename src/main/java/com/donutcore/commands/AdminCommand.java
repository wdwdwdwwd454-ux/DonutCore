package com.donutcore.commands;

import com.donutcore.DonutCore;
import com.donutcore.utils.LocationUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class AdminCommand implements CommandExecutor {
    private final DonutCore plugin;
    public AdminCommand(DonutCore plugin){ this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("economy.admin")) {
            sender.sendMessage(TextUtil.color("&cNo permission."));
            return true;
        }
        if (args.length > 0) {
            String sub = args[0].toLowerCase();
            if (sub.equals("reload")) {
                plugin.getConfigManager().reload();
                if (plugin.getPortalManager() != null) plugin.getPortalManager().reload();
                if (plugin.getScoreboardManager() != null) { plugin.getScoreboardManager().stop(); plugin.getScoreboardManager().start(); }
                sender.sendMessage(TextUtil.color("&#37BFF9DonutCore reloaded!"));
                return true;
            }
            if (sub.equals("setspawn") && sender instanceof Player p) {
                plugin.getConfigManager().config().set("LOCATIONS.SPAWN-LOCATION", LocationUtil.serialize(p.getLocation()));
                saveConfig();
                sender.sendMessage(TextUtil.color("&aSpawn location set."));
                return true;
            }
            if (sub.equals("setafk") && sender instanceof Player p) {
                plugin.getConfigManager().config().set("LOCATIONS.AFK-LOCATION", LocationUtil.serialize(p.getLocation()));
                saveConfig();
                sender.sendMessage(TextUtil.color("&aAFK location set."));
                return true;
            }
        }
        sender.sendMessage(TextUtil.color("&#37BFF9DonutCore &7v1.0.0"));
        sender.sendMessage(TextUtil.color("&7/donutcore reload | setspawn | setafk"));
        return true;
    }

    private void saveConfig() {
        try {
            plugin.getConfigManager().config().save(new java.io.File(plugin.getDataFolder(), "config.yml"));
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to save config.yml: " + e.getMessage());
        }
    }
}
