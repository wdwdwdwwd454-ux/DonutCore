package com.donutcore.tpa;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class TpaCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final TpaManager tpa;

    public TpaCommand(DonutCore plugin, TpaManager tpa) {
        this.plugin = plugin;
        this.tpa = tpa;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.TPA", true)) {
            player.sendMessage(TextUtil.color("&cThis command is disabled."));
            return true;
        }
        String name = command.getName().toLowerCase();
        switch (name) {
            case "tpa", "tpahere" -> {
                if (args.length < 1) { player.sendMessage(TextUtil.color("&cUsage: /" + name + " <player>")); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { player.sendMessage(TextUtil.color("&cPlayer not found.")); return true; }
                tpa.send(player, target, name.equals("tpa") ? TpaManager.Type.TO : TpaManager.Type.HERE);
            }
            case "tpaccept" -> {
                Player from = args.length >= 1 ? Bukkit.getPlayerExact(args[0]) : null;
                boolean confirm = plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".TPA_CONFIRM_MENUS", false)
                        || plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".tpaConfirmMenus", false);
                if (confirm && from != null && plugin.getConfirmManager() != null) {
                    var req = tpa.getIncoming(player.getUniqueId());
                    String here = req != null && req.type == com.donutcore.tpa.TpaManager.Type.HERE ? "here" : "";
                    plugin.getConfirmManager().openTpaConfirm(player, from, here);
                } else {
                    tpa.accept(player, from);
                }
            }
            case "tpdeny" -> {
                Player from = args.length >= 1 ? Bukkit.getPlayerExact(args[0]) : null;
                tpa.deny(player, from);
            }
            case "tpcancel" -> tpa.cancel(player);
            default -> { return false; }
        }
        return true;
    }
}
