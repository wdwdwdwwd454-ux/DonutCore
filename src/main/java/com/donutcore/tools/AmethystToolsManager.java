package com.donutcore.tools;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AmethystToolsManager {
    private final DonutCore plugin;
    private final NamespacedKey keyType;
    private final NamespacedKey keyUses;
    private final NamespacedKey keyTimeBased;
    private final NamespacedKey keyExpiresAt;
    private final NamespacedKey keyLastUsedBy;

    public AmethystToolsManager(DonutCore plugin) {
        this.plugin = plugin;
        this.keyType = new NamespacedKey(plugin, "tool_type");
        this.keyUses = new NamespacedKey(plugin, "tool_uses");
        this.keyTimeBased = new NamespacedKey(plugin, "tool_timebased");
        this.keyExpiresAt = new NamespacedKey(plugin, "tool_expires");
        this.keyLastUsedBy = new NamespacedKey(plugin, "tool_lastusedby");
    }

    private FileConfiguration cfg() { return plugin.getConfigManager().amethystTools(); }

    public boolean isAmethystTool(ItemStack item) {
        return getToolType(item) != null;
    }

    public String getToolType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String t = pdc.get(keyType, PersistentDataType.STRING);
        return t;
    }

    public ItemStack create(String type, Player owner, int durationSeconds) {
        FileConfiguration c = cfg();
        if (c == null) return null;
        String base = "tools." + type;
        if (!c.contains(base)) return null;
        Material mat = Material.matchMaterial(c.getString(base + ".material", "NETHERITE_PICKAXE"));
        if (mat == null) mat = Material.NETHERITE_PICKAXE;
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        String name = c.getString(base + ".name", type);
        meta.setDisplayName(TextUtil.color(name));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);

        for (String ench : c.getStringList(base + ".enchantments")) {
            String[] parts = ench.split(":");
            Enchantment e = Enchantment.getByName(parts[0].toUpperCase(Locale.ROOT));
            if (e != null) {
                int lvl = parts.length > 1 ? parseIntSafe(parts[1], 1) : 1;
                meta.addEnchant(e, lvl, true);
            }
        }
        if (c.getBoolean(base + ".show-glow", true) && !meta.hasEnchants()) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(keyType, PersistentDataType.STRING, type);
        pdc.set(keyTimeBased, PersistentDataType.BYTE, (byte) 1);
        int seconds = durationSeconds > 0 ? durationSeconds : c.getInt("settings.default-time-seconds", 86400);
        pdc.set(keyExpiresAt, PersistentDataType.LONG, System.currentTimeMillis() + seconds * 1000L);
        pdc.set(keyUses, PersistentDataType.INTEGER, 0);
        if (owner != null) pdc.set(keyLastUsedBy, PersistentDataType.STRING, owner.getName());

        meta.setLore(buildLore(type, meta, 0, true));
        item.setItemMeta(meta);
        return item;
    }

    public List<String> buildLore(String type, ItemMeta meta, int uses, boolean update) {
        FileConfiguration c = cfg();
        String base = "tools." + type;
        List<String> tpl = c.getStringList(base + ".lore");
        if (tpl.isEmpty()) tpl = List.of("");
        String lastUsedBy = "N/A";
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        long exp = pdc.getOrDefault(keyExpiresAt, PersistentDataType.LONG, 0L);
        long remain = Math.max(0, (exp - System.currentTimeMillis()) / 1000L);
        String timerDisplay = formatTime(remain);
        String last = pdc.get(keyLastUsedBy, PersistentDataType.STRING);
        if (last != null) lastUsedBy = last;

        List<String> out = new ArrayList<>();
        for (String line : tpl) {
            out.add(TextUtil.apply(line, Map.of(
                    "uses", timerDisplay,
                    "timer", timerDisplay,
                    "time", timerDisplay,
                    "timeleft", timerDisplay,
                    "lastusedby", lastUsedBy
            )));
        }
        return out;
    }

    public void tickTimers() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean changed = false;
            for (ItemStack item : p.getInventory().getContents()) {
                if (updateItemTimer(item, now)) changed = true;
            }
            for (ItemStack item : p.getEnderChest().getContents()) {
                updateItemTimer(item, now);
            }
            if (p.getOpenInventory() != null) {
                var top = p.getOpenInventory().getTopInventory();
                if (top != null) {
                    for (ItemStack item : top.getContents()) {
                        updateItemTimer(item, now);
                    }
                }
            }
            if (changed) p.updateInventory();
        }
    }

    public boolean updateItemTimer(ItemStack item, long now) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String type = pdc.get(keyType, PersistentDataType.STRING);
        if (type == null) return false;
        long exp = pdc.getOrDefault(keyExpiresAt, PersistentDataType.LONG, 0L);
        if (exp <= 0) return false;
        if (now >= exp) {
            item.setAmount(0);
            item.setType(Material.AIR);
            return true;
        }
        meta.setLore(buildLore(type, meta, 0, true));
        item.setItemMeta(meta);
        return true;
    }

    private String formatTime(long seconds) {
        long d = seconds / 86400;
        long h = (seconds % 86400) / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }

    /**
     * Consume one use. Returns true if the tool is still valid after use.
     * For time-based tools, checks expiry.
     */
    public boolean consumeUse(Player player, ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        boolean timeBased = pdc.getOrDefault(keyTimeBased, PersistentDataType.BYTE, (byte) 0) == 1;
        if (timeBased) {
            long exp = pdc.getOrDefault(keyExpiresAt, PersistentDataType.LONG, 0L);
            if (System.currentTimeMillis() >= exp) {
                return false;
            }
        } else {
            int uses = pdc.getOrDefault(keyUses, PersistentDataType.INTEGER, 0);
            if (uses <= 0) return false;
            pdc.set(keyUses, PersistentDataType.INTEGER, uses - 1);
        }
        pdc.set(keyLastUsedBy, PersistentDataType.STRING, player.getName());
        String type = pdc.get(keyType, PersistentDataType.STRING);
        meta.setLore(buildLore(type, meta, 0, true));
        item.setItemMeta(meta);
        return true;
    }

    public boolean isExpired(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        boolean timeBased = pdc.getOrDefault(keyTimeBased, PersistentDataType.BYTE, (byte) 0) == 1;
        if (!timeBased) return false;
        long exp = pdc.getOrDefault(keyExpiresAt, PersistentDataType.LONG, 0L);
        return System.currentTimeMillis() >= exp;
    }

    private int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }
}