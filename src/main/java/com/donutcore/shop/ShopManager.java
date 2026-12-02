package com.donutcore.shop;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;

public final class ShopManager {
    private final DonutCore plugin;

    public ShopManager(DonutCore plugin) { this.plugin = plugin; }

    private String msg(String path, String def) {
        FileConfiguration m = plugin.getConfigManager().messages();
        if (m == null) return def;
        return m.getString(path, def);
    }

    public FileConfiguration shopConfig() {
        FileConfiguration merged = plugin.getConfigManager().shop();
        
        File shopsDir = new File(plugin.getDataFolder(), "shops");
        loadExtraShops(merged, shopsDir);
        File shopDir = new File(plugin.getDataFolder(), "shop");
        loadExtraShops(merged, shopDir);
        return merged;
    }

    private void loadExtraShops(FileConfiguration merged, File dir) {
        if (!dir.exists() || !dir.isDirectory()) return;
        File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".yml") || n.toLowerCase(Locale.ROOT).endsWith(".yaml"));
        if (files == null) return;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            try {
                FileConfiguration extra = YamlConfiguration.loadConfiguration(f);
                
                ConfigurationSection extraCats = extra.getConfigurationSection("CATEGORIES");
                if (extraCats == null) {
                    
                    String catKey = extra.getString("CATEGORY-KEY", extra.getString("KEY", ""));
                    String menuKey = extra.getString("MENU-KEY", extra.getString("OPEN-MENU-KEY", ""));
                    if (!catKey.isEmpty()) {
                        String base = "CATEGORIES." + catKey;
                        for (String k : extra.getKeys(false)) {
                            if (k.equalsIgnoreCase("MENU-KEY") || k.equalsIgnoreCase("OPEN-MENU-KEY") || k.equalsIgnoreCase("CATEGORY-KEY") || k.equalsIgnoreCase("KEY")) continue;
                            if (extra.isConfigurationSection(k) && !isLikelyMenu(k, extra)) {
                                
                            }
                        }
                        merged.set(base + ".ENABLED", extra.getBoolean("ENABLED", true));
                        if (extra.contains("MATERIAL")) merged.set(base + ".MATERIAL", extra.getString("MATERIAL"));
                        if (extra.contains("DISPLAY-NAME")) merged.set(base + ".DISPLAY-NAME", extra.getString("DISPLAY-NAME"));
                        if (extra.contains("SLOT")) merged.set(base + ".SLOT", extra.getInt("SLOT"));
                        if (extra.contains("LORE")) merged.set(base + ".LORE", extra.getStringList("LORE"));
                        if (extra.contains("OPEN-MENU")) merged.set(base + ".OPEN-MENU", extra.getString("OPEN-MENU"));
                    }
                } else {
                    ConfigurationSection mCats = merged.getConfigurationSection("CATEGORIES");
                    if (mCats == null) { merged.createSection("CATEGORIES"); mCats = merged.getConfigurationSection("CATEGORIES"); }
                    for (String key : extraCats.getKeys(false)) {
                        if (key.equals("MENU-TITLE") || key.equals("MENU-SIZE")) {
                            if (!merged.contains("CATEGORIES." + key)) merged.set("CATEGORIES." + key, extraCats.get(key));
                            continue;
                        }
                        merged.set("CATEGORIES." + key, extraCats.get(key));
                    }
                }
                
                for (String key : extra.getKeys(false)) {
                    if (key.equals("CATEGORIES")) continue;
                    if (extra.isConfigurationSection(key) && (key.toUpperCase(Locale.ROOT).endsWith("-MENU") || key.toUpperCase(Locale.ROOT).contains("MENU"))) {
                        
                        if (!merged.isConfigurationSection(key) || key.toUpperCase(Locale.ROOT).startsWith("EXTRA")) {
                            merged.set(key, extra.getConfigurationSection(key));
                        }
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load extra shop file " + f.getName() + ": " + e.getMessage());
            }
        }
    }

    private boolean isLikelyMenu(String key, FileConfiguration c) {
        String u = key.toUpperCase(Locale.ROOT);
        return u.endsWith("-MENU") || u.contains("MENU");
    }

    public void openCategories(Player player) {
        if (!plugin.getConfigManager().config().getBoolean("FEATURES.SHOP", true)) {
            player.sendMessage(TextUtil.color(msg("SHOP.DISABLED", "&cThis feature is disabled.")));
            return;
        }
        FileConfiguration s = shopConfig();
        ConfigurationSection cats = s.getConfigurationSection("CATEGORIES");
        if (cats == null) { player.sendMessage(TextUtil.color(msg("SHOP.NOT-CONFIGURED", "&cShop not configured."))); return; }
        String title = cats.getString("MENU-TITLE", "&8Shop");
        int size = cats.getInt("MENU-SIZE", 27);
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("shop_categories");
        Inventory inv = MenuUtil.create(holder, size, title);
        int extraCount = 0;
        for (String key : cats.getKeys(false)) {
            if (key.equals("MENU-TITLE") || key.equals("MENU-SIZE")) continue;
            if (cats.contains(key + ".ENABLED") && !cats.getBoolean(key + ".ENABLED", true)) continue;
            
            if (key.toUpperCase(Locale.ROOT).startsWith("EXTRA")) {
                extraCount++;
                if (extraCount > 10) continue;
            }
            int slot = cats.getInt(key + ".SLOT", -1);
            if (slot < 0 || slot >= inv.getSize()) continue;
            String mat = cats.getString(key + ".MATERIAL", "BARRIER");
            String name = cats.getString(key + ".DISPLAY-NAME", key);
            List<String> lore = cats.getStringList(key + ".LORE");
            inv.setItem(slot, ItemUtil.build(mat, name, lore, Map.of()));
            holder.actions().put(slot, "CAT:" + key);
        }
        player.openInventory(inv);
        SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
    }

    public void openCategory(Player player, String categoryKey) {
        FileConfiguration s = shopConfig();
        String openMenu = s.getString("CATEGORIES." + categoryKey + ".OPEN-MENU", "");
        String menuKey = openMenu.replace("{", "").replace("}", "").trim();
        if (menuKey.isEmpty()) return;
        String path = menuKey.toUpperCase(Locale.ROOT).replace('-', '_');
        if (!s.isConfigurationSection(path)) {
            for (String k : s.getKeys(false)) {
                if (k.equalsIgnoreCase(menuKey)) { path = k; break; }
            }
        }
        openCategoryPath(player, path);
    }

    public void openCategoryPath(Player player, String path) {
        FileConfiguration s = shopConfig();
        ConfigurationSection sec = s.getConfigurationSection(path);
        if (sec == null) { player.sendMessage(TextUtil.color(msg("SHOP.CATEGORY-UNAVAILABLE", "&cShop category unavailable."))); return; }
        String title = sec.getString("TITLE", "&8Shop");
        int size = sec.getInt("SIZE", 27);
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("shop_items:" + path);
        Inventory inv = MenuUtil.create(holder, size, title);
        for (String itemKey : sec.getKeys(false)) {
            if (itemKey.equals("TITLE") || itemKey.equals("SIZE") || itemKey.equals("CURRENCY") || itemKey.equals("BACK-BUTTON-SLOT")) continue;
            if (!sec.isConfigurationSection(itemKey)) continue;
            int slot = sec.getInt(itemKey + ".SLOT", -1);
            if (slot < 0 || slot >= inv.getSize()) continue;
            String mat = sec.getString(itemKey + ".MATERIAL", "BARRIER");
            String name = sec.getString(itemKey + ".DISPLAY-NAME", itemKey);
            List<String> lore = sec.getStringList(itemKey + ".LORE");
            inv.setItem(slot, ItemUtil.build(mat, name, lore, Map.of()));
            holder.actions().put(slot, "ITEM:" + itemKey);
        }
        int backSlot = sec.getInt("BACK-BUTTON-SLOT", -1);
        if (backSlot >= 0 && backSlot < inv.getSize()) {
            ConfigurationSection back = s.getConfigurationSection("BACK-BUTTON");
            String mat = back != null ? back.getString("MATERIAL", "RED_STAINED_GLASS_PANE") : "RED_STAINED_GLASS_PANE";
            String name = back != null ? back.getString("DISPLAY-NAME", "&cʙᴀᴄᴋ") : "&cʙᴀᴄᴋ";
            List<String> lore = back != null ? back.getStringList("LORE") : List.of("&fClick to return");
            inv.setItem(backSlot, ItemUtil.build(mat, name, lore, Map.of()));
            holder.actions().put(backSlot, "BACK");
        }
        player.openInventory(inv);
    }

    public boolean buy(Player player, String menuPath, String itemKey, int quantity) {
        FileConfiguration s = shopConfig();
        ConfigurationSection item = s.getConfigurationSection(menuPath + "." + itemKey);
        if (item == null) return false;
        String currency = item.getString("CURRENCY", s.getString(menuPath + ".CURRENCY", "MONEY"));
        Material mat = ItemUtil.material(item.getString("MATERIAL"), null);
        if (mat == null) return false;
        double per = item.getDouble("PRICE-PER-UNIT", -1);
        if (per < 0) per = item.getDouble("PRICE", 0);
        if (quantity < 1) quantity = 1;
        int maxQty = Math.max(1, item.getInt("MAX-QUANTITY", 64));
        if (quantity > maxQty) quantity = maxQty;
        double total = per * quantity;
        plugin.getEconomyManager().ensureProfile(player);
        if ("SHARD".equalsIgnoreCase(currency) || "SHARDS".equalsIgnoreCase(currency)) {
            int shards = plugin.getDatabaseManager().getProfileInt(player.getUniqueId(), "shards");
            if (shards < (int) Math.ceil(total)) {
                player.sendMessage(TextUtil.color(plugin.getConfigManager().menus().getString("PURCHASE-SHOP-MENU.MESSAGES.ERROR.NO_SHARDS", msg("SHOP.NO-SHARDS", "&cNot enough shards."))));
                SoundUtil.play(plugin, player, "SHOP.NO-MONEY");
                return false;
            }
            plugin.getDatabaseManager().setProfileInt(player.getUniqueId(), "shards", shards - (int) Math.ceil(total));
        } else {
            double bal = plugin.getEconomyManager().getBalance(player.getUniqueId());
            if (bal < total) {
                player.sendMessage(TextUtil.color(plugin.getConfigManager().menus().getString("PURCHASE-SHOP-MENU.MESSAGES.ERROR.NO_MONEY", msg("SHOP.NO-MONEY", "&cNot enough money."))));
                SoundUtil.play(plugin, player, "SHOP.NO-MONEY");
                return false;
            }
            plugin.getEconomyManager().setBalance(player.getUniqueId(), bal - total);
        }

        boolean giveItem = item.getBoolean("GIVE-ITEM", true);
        if (giveItem) {
            ItemStack stack = new ItemStack(mat, quantity);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
            if (!leftover.isEmpty()) {
                leftover.values().forEach(it -> player.getWorld().dropItemNaturally(player.getLocation(), it));
            }
        }

        String command = item.getString("COMMAND", "");
        if (command != null && !command.isBlank()) {
            String cmd = command.replace("{username}", player.getName())
                    .replace("{player}", player.getName())
                    .replace("{amount}", String.valueOf(quantity));
            if (cmd.startsWith("/")) cmd = cmd.substring(1);
            org.bukkit.Bukkit.dispatchCommand(org.bukkit.Bukkit.getConsoleSender(), cmd);
        }

        String msg = plugin.getConfigManager().menus().getString("PURCHASE-SHOP-MENU.MESSAGES.SUCCESS.MONEY", this.msg("SHOP.BUY-SUCCESS-MONEY", "&7Bought {quantity} {item-name} for ${amount}"));
        if ("SHARD".equalsIgnoreCase(currency) || "SHARDS".equalsIgnoreCase(currency)) {
            msg = plugin.getConfigManager().menus().getString("PURCHASE-SHOP-MENU.MESSAGES.SUCCESS.SHARDS", this.msg("SHOP.BUY-SUCCESS-SHARDS", "&7Bought {item-name} for {amount} shards"));
        }
        player.sendMessage(TextUtil.apply(msg, Map.of(
                "quantity", String.valueOf(quantity),
                "item-name", item.getString("DISPLAY-NAME", mat.name()),
                "amount", plugin.getEconomyManager().format(total))));
        SoundUtil.play(plugin, player, "SHOP.BUY-SUCCESS");
        return true;
    }
}
