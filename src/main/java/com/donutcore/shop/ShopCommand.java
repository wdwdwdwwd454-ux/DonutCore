package com.donutcore.shop;

import com.donutcore.DonutCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ShopCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final ShopManager shop;

    public ShopCommand(DonutCore plugin, ShopManager shop) {
        this.plugin = plugin; this.shop = shop;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!plugin.isCommandEnabled("shop") || !plugin.isFeatureEnabled("SHOP")) {
            player.sendMessage(com.donutcore.utils.TextUtil.color(plugin.commandDisabledMessage()));
            return true;
        }
        String perm = plugin.commandPermission("shop", "");
        if (perm != null && !perm.isBlank() && !player.hasPermission(perm)) {
            player.sendMessage(com.donutcore.utils.TextUtil.color(plugin.noPermissionMessage()));
            return true;
        }
        shop.openCategories(player);
        return true;
    }
}
