package com.donutcore.billford;

import com.donutcore.DonutCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class BillfordCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final BillfordManager billford;
    public BillfordCommand(DonutCore plugin, BillfordManager billford) { this.plugin = plugin; this.billford = billford; }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        billford.open(player);
        return true;
    }
}
