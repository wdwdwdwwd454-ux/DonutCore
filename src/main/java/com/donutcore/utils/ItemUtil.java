package com.donutcore.utils;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ItemUtil {
    private ItemUtil() {
    }

    public static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) return fallback;
        Material mat = Material.matchMaterial(name.trim());
        return mat == null ? fallback : mat;
    }

    public static ItemStack build(String materialName, String name, List<String> lore, Map<String, String> placeholders) {
        Material mat = material(materialName, Material.BARRIER);
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(TextUtil.apply(name == null ? "" : name, placeholders));
            meta.setLore(TextUtil.applyList(lore, placeholders));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack playerHead(OfflinePlayer player, String name, List<String> lore, Map<String, String> placeholders) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            skull.setOwningPlayer(player);
            skull.setDisplayName(TextUtil.apply(name == null ? player.getName() : name, placeholders));
            skull.setLore(TextUtil.applyList(lore, placeholders));
            skull.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            item.setItemMeta(skull);
        }
        return item;
    }

    public static boolean isAir(ItemStack item) {
        return item == null || item.getType().isAir();
    }
}
