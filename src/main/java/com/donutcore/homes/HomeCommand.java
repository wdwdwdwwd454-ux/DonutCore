package com.donutcore.homes;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class HomeCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final HomesManager homes;

    public HomeCommand(DonutCore plugin, HomesManager homes) {
        this.plugin = plugin;
        this.homes = homes;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.HOME", true)) {
            player.sendMessage(TextUtil.color("&cThis command is disabled."));
            return true;
        }
        plugin.getEconomyManager().ensureProfile(player);
        if (args.length == 0) {
            plugin.getMenuManager().openHomes(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "set" -> {
                int slot = args.length >= 2 ? homes.parseSlot(args[1]) : 1;
                if (slot < 1 || slot > homes.getMaxHomes(player)) {
                    player.sendMessage(TextUtil.color(plugin.msg("HOME.NO-PERMISSION", "&cYou do not have permission to access this home slot.")));
                    return true;
                }
                homes.setHome(player.getUniqueId(), slot, player.getLocation());
                player.sendMessage(TextUtil.color(plugin.msg("HOME.SET", "&7Home set")));
                return true;
            }
            case "delete", "del", "remove" -> {
                int slot = args.length >= 2 ? homes.parseSlot(args[1]) : -1;
                if (slot < 1 || slot > 10) {
                    player.sendMessage(TextUtil.color("&cUsage: /home delete <1-10>"));
                    return true;
                }
                homes.deleteHome(player.getUniqueId(), slot);
                player.sendMessage(TextUtil.color(plugin.msg("HOME.DELETED", "&7Home deleted")));
                return true;
            }
            default -> {
                int slot = homes.parseSlot(sub);
                if (slot < 1 || slot > homes.getMaxHomes(player)) {
                    plugin.getMenuManager().openHomes(player);
                    return true;
                }
                Location loc = homes.getHome(player.getUniqueId(), slot);
                if (loc == null || loc.getWorld() == null) {
                    player.sendMessage(TextUtil.color("&cNo home set."));
                    return true;
                }
                if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, loc, "HOME");
                else { player.teleport(loc); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); }
                return true;
            }
        }
    }
}
