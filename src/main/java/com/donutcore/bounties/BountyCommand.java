package com.donutcore.bounties;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class BountyCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final BountyManager bounties;
    public BountyCommand(DonutCore plugin, BountyManager bounties) { this.plugin = plugin; this.bounties = bounties; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.BOUNTY", true)) {
            sender.sendMessage(TextUtil.color("&cThis command is disabled.")); return true;
        }
        if (!(sender instanceof Player player)) return true;
        if (args.length == 0) { bounties.openList(player); return true; }
        String sub = args[0].toLowerCase();
        if (sub.equals("add") && args.length >= 3) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            if (target.getName() == null && !target.hasPlayedBefore()) {
                player.sendMessage(TextUtil.color(plugin.msg("BOUNTY.PLAYER-NOT-EXIST","&cThat player does not exist."))); return true;
            }
            try {
                double amount = parseAmount(args[2]);
                if (plugin.getConfirmManager() != null) plugin.getConfirmManager().openBountyConfirm(player, target, amount);
                else bounties.add(player, target, amount);
            } catch (Exception e) {
                player.sendMessage(TextUtil.color("&cInvalid amount."));
            }
            return true;
        }
        if (sub.equals("check") && args.length >= 2) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            double total = bounties.getTotal(target.getUniqueId().toString());
            String name = target.getName() == null ? args[1] : target.getName();
            if (total <= 0) player.sendMessage(TextUtil.color(plugin.msg("BOUNTY.NO-BOUNTY","&cThe user does not have a bounty.")));
            else player.sendMessage(TextUtil.apply(plugin.msg("BOUNTY.PLAYER-HAS-BOUNTY","&#37BFF9{player} &7has a bounty of &c${amount}"),
                    Map.of("player", name, "amount", plugin.getEconomyManager().format(total))));
            return true;
        }
        bounties.openList(player);
        return true;
    }

    private double parseAmount(String raw) {
        String s = raw.trim().toUpperCase();
        double mult = 1;
        if (s.endsWith("K")) { mult = 1_000; s = s.substring(0, s.length()-1); }
        else if (s.endsWith("M")) { mult = 1_000_000; s = s.substring(0, s.length()-1); }
        else if (s.endsWith("B")) { mult = 1_000_000_000; s = s.substring(0, s.length()-1); }
        return Double.parseDouble(s) * mult;
    }
}
