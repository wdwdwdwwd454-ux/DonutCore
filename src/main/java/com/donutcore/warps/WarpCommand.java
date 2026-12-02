package com.donutcore.warps;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class WarpCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final WarpManager warps;

    public WarpCommand(DonutCore plugin, WarpManager warps) {
        this.plugin = plugin;
        this.warps = warps;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.WARP", true)) {
            sender.sendMessage(TextUtil.color("&cThis command is disabled."));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(TextUtil.color("&7Warps: &f" + String.join(", ", warps.listWarps())));
            return true;
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("set") && sender.hasPermission("economy.admin") && sender instanceof Player p && args.length >= 2) {
            warps.setWarp(args[1], p.getLocation());
            sender.sendMessage(TextUtil.color("&aWarp set: &f" + args[1]));
            return true;
        }
        if ((sub.equals("del") || sub.equals("delete")) && sender.hasPermission("economy.admin") && args.length >= 2) {
            sender.sendMessage(TextUtil.color(warps.deleteWarp(args[1]) ? "&aWarp deleted." : "&cWarp not found."));
            return true;
        }
        if (!(sender instanceof Player player)) return true;
        var loc = warps.getWarp(args[0]);
        if (loc == null || loc.getWorld() == null) {
            sender.sendMessage(TextUtil.color("&cWarp not found."));
            return true;
        }
        if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, loc, "WARP");
        else { player.teleport(loc); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); }
        return true;
    }
}
