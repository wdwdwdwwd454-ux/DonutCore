package com.donutcore.utils;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class MenuUtil {
    private MenuUtil() {}

    public static Inventory create(InventoryHolder holder, int size, String title) {
        int safe = size;
        if (safe < 9 || safe > 54 || safe % 9 != 0) safe = 27;
        return Bukkit.createInventory(holder, safe, TextUtil.color(title == null ? "&8Menu" : title));
    }
}
