package com.donutcore;

import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EnderChestCommand implements CommandExecutor, Listener {
    private final DonutCore plugin;
    private final Map<UUID, Inventory> ecViews = new HashMap<>();

    public EnderChestCommand(DonutCore plugin) {
        this.plugin = plugin;
    }

    private void openEc(Player player) {
        if (!player.hasPermission("economy.ec")) {
            player.sendMessage(TextUtil.color("&cNo permission."));
            return;
        }
        Inventory real = player.getEnderChest();
        Inventory view = Bukkit.createInventory(null, 54, TextUtil.color("&8Ender Chest"));
        for (int i = 0; i < Math.min(27, real.getSize()); i++) {
            ItemStack it = real.getItem(i);
            if (it != null && it.getType() != Material.AIR) view.setItem(i, it.clone());
        }
        ecViews.put(player.getUniqueId(), view);
        player.openInventory(view);
        SoundUtil.play(plugin, player, "ENDER_CHEST.OPEN");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        openEc(player);
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.ENDER_CHEST) return;
        Player player = event.getPlayer();
        if (!player.hasPermission("economy.ec")) return;
        event.setCancelled(true);
        openEc(player);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        Player player = (Player) event.getPlayer();
        Inventory view = ecViews.remove(player.getUniqueId());
        if (view == null) return;
        Inventory real = player.getEnderChest();
        for (int i = 0; i < Math.min(27, real.getSize()); i++) {
            ItemStack it = view.getItem(i);
            real.setItem(i, (it == null || it.getType() == Material.AIR) ? null : it.clone());
        }
        SoundUtil.play(plugin, player, "ENDER_CHEST.CLOSE");
    }
}
