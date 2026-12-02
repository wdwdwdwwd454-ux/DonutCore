package com.donutcore.sell;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SellManager {
    private final DonutCore plugin;

    public SellManager(DonutCore plugin) { this.plugin = plugin; }

    public void openSellMenu(Player player) {
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("sell");
        String title = plugin.getConfigManager().menus().getString("SELL-MENU.TITLE", "&8ᴘʟᴀᴄᴇ ɪᴛᴇᴍѕ ɪɴ ʜᴇʀᴇ ᴛᴏ ѕᴇʟʟ");
        Inventory inv = MenuUtil.create(holder, 36, title);

        var m = plugin.getConfigManager().menus();
        List<Integer> levels = m.getIntegerList("PROGRESS-MENU.LEVEL");

        String[] cats = {"CROPS", "ORES", "MOBS", "NATURAL", "ARMOR-AND-TOOLS", "FISH", "BOOK", "POTIONS", "BLOCKS"};
        int slot = 27;
        for (String cat : cats) {
            if (slot >= inv.getSize()) break;
            String keyCat = cat.replace('-', '_');
            double earned = getCategoryEarned(player, keyCat);
            List<Long> lvls = levels();
            int levelIdx = 0;
            for (int i = 0; i < lvls.size(); i++) if (earned >= lvls.get(i)) levelIdx = i + 1;
            long next = levelIdx < lvls.size() ? lvls.get(levelIdx) : (lvls.isEmpty() ? 0 : lvls.get(lvls.size() - 1));
            long prev = levelIdx > 0 && levelIdx - 1 < lvls.size() ? lvls.get(levelIdx - 1) : 0;
            double span = Math.max(1, (double) next - (double) prev);
            double inLevel = Math.max(0, earned - (double) prev);
            double pct = levelIdx >= lvls.size() ? 100 : Math.min(100, (inLevel / span) * 100.0);
            String nextMult = levelIdx >= lvls.size() ? String.format(Locale.US, "%.2fx", multiplierValue(levelIdx)) : String.format(Locale.US, "%.2fx", multiplierValue(levelIdx + 1));
            Map<String, String> ph = new HashMap<>();
            ph.put("next_multiplier", nextMult);
            ph.put("porcentage_level", progressBar(pct));
            ph.put("porcentage", String.format(java.util.Locale.US, "%.1f", pct));
            ph.put("current_multiplier", String.format(Locale.US, "%.2fx", multiplierValue(levelIdx)));
            String bp = "SELL-MENU." + cat + "-BUTTON";
            inv.setItem(slot, ItemUtil.build(
                    m.getString(bp + ".MATERIAL", "PAPER"),
                    m.getString(bp + ".TITLE", cat),
                    m.getStringList(bp + ".LORE"), ph));

            slot++;
        }
        player.openInventory(inv);
    }

    private String progressBar(double pct) {
        int filled = (int) Math.round(Math.max(0, Math.min(100, pct)) / 10.0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) sb.append(i < filled ? "&#6BF18D■" : "&7■");
        return sb.toString();
    }

    public void sellInventory(Player player, Inventory inv) {
        sellInventory(player, inv, false);
    }

    public void sellInventory(Player player, Inventory inv, boolean silentIfEmpty) {
        plugin.getEconomyManager().ensureProfile(player);
        double total = 0;
        int count = 0;
        Map<Material, Integer> sold = new HashMap<>();
        Map<String, Double> categoryBaseTotals = new HashMap<>();

        for (int i = 0; i < Math.min(27, inv.getSize()); i++) {
            ItemStack it = inv.getItem(i);
            if (ItemUtil.isAir(it)) continue;
            double worth = plugin.getEconomyManager().worthOf(it.getType());
            if (worth <= 0) continue;
            String cat = normalizeCategory(findCategory(it.getType()));
            double base = worth * it.getAmount();
            categoryBaseTotals.merge(cat, base, Double::sum);
            sold.merge(it.getType(), it.getAmount(), Integer::sum);
            count += it.getAmount();
            inv.setItem(i, null);
        }
        if (count <= 0 || categoryBaseTotals.isEmpty()) {
            if (!silentIfEmpty) player.sendMessage(TextUtil.color("&cNo sellable items found."));
            return;
        }

        Map<String, Double> beforeByCat = new HashMap<>();
        for (String cat : categoryBaseTotals.keySet()) {
            beforeByCat.put(cat, getCategoryEarned(player, cat));
        }
        for (var e : categoryBaseTotals.entrySet()) {
            String cat = e.getKey();
            double base = e.getValue();
            double mult = multiplierForCategory(cat, beforeByCat.getOrDefault(cat, 0.0));
            total += base * mult;
        }

        plugin.getEconomyManager().addBalance(player.getUniqueId(), total);
        recordHistory(player, sold);
        updateMoneyMade(player, total);
        for (var e : categoryBaseTotals.entrySet()) {
            addCategoryEarned(player, e.getKey(), e.getValue());
        }

        String msg = plugin.getConfigManager().config().getString("SETTINGS.SELL-MESSAGE", "&#6BF18D+%amount%");
        player.sendMessage(TextUtil.apply(msg, Map.of("amount", plugin.getEconomyManager().format(total), "price", plugin.getEconomyManager().format(total))));
        SoundUtil.play(plugin, player, "SELL.SOUND");
        notifyLevelUps(player, beforeByCat, categoryBaseTotals);
    }

public void sellAll(Player player) {
        plugin.getEconomyManager().ensureProfile(player);
        double total = 0;
        int count = 0;
        Map<Material, Integer> sold = new HashMap<>();
        Map<String, Double> categoryBaseTotals = new HashMap<>();
        boolean sellShulkers = plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".SELL_SHULKERS", true);
        var pinv = player.getInventory();
        for (int i = 0; i < pinv.getSize(); i++) {
            ItemStack it = pinv.getItem(i);
            if (ItemUtil.isAir(it)) continue;
            if (sellShulkers && it.getType().name().endsWith("SHULKER_BOX")) {
                var meta = it.getItemMeta();
                if (meta instanceof org.bukkit.inventory.meta.BlockStateMeta bsm && bsm.getBlockState() instanceof org.bukkit.block.ShulkerBox box) {
                    for (ItemStack content : box.getInventory().getContents()) {
                        if (ItemUtil.isAir(content)) continue;
                        double w = plugin.getEconomyManager().worthOf(content.getType());
                        if (w <= 0) continue;
                        String c = normalizeCategory(findCategory(content.getType()));
                        double base = w * content.getAmount();
                        categoryBaseTotals.merge(c, base, Double::sum);
                        sold.merge(content.getType(), content.getAmount(), Integer::sum);
                        count += content.getAmount();
                    }
                    box.getInventory().clear();
                    bsm.setBlockState(box);
                    it.setItemMeta(bsm);
                }
                pinv.setItem(i, null);
                continue;
            }
            double worth = plugin.getEconomyManager().worthOf(it.getType());
            if (worth <= 0) continue;
            String cat = normalizeCategory(findCategory(it.getType()));
            double base = worth * it.getAmount();
            categoryBaseTotals.merge(cat, base, Double::sum);
            sold.merge(it.getType(), it.getAmount(), Integer::sum);
            count += it.getAmount();
            pinv.setItem(i, null);
        }
        if (count <= 0 || categoryBaseTotals.isEmpty()) {
            player.sendMessage(TextUtil.color("&cNo sellable items found."));
            return;
        }

        Map<String, Double> beforeByCat = new HashMap<>();
        for (String cat : categoryBaseTotals.keySet()) beforeByCat.put(cat, getCategoryEarned(player, cat));
        for (var e : categoryBaseTotals.entrySet()) {
            total += e.getValue() * multiplierForCategory(e.getKey(), beforeByCat.getOrDefault(e.getKey(), 0.0));
        }

        plugin.getEconomyManager().addBalance(player.getUniqueId(), total);
        recordHistory(player, sold);
        updateMoneyMade(player, total);
        for (var e : categoryBaseTotals.entrySet()) addCategoryEarned(player, e.getKey(), e.getValue());

        String msg = plugin.getConfigManager().config().getString("SETTINGS.SELL-MESSAGE", "&#6BF18D+$%price%");
        player.sendMessage(TextUtil.apply(msg, Map.of("price", plugin.getEconomyManager().format(total), "amount", plugin.getEconomyManager().format(total))));
        notifyLevelUps(player, beforeByCat, categoryBaseTotals);
    }

    public void returnItems(Player player, Inventory inv) {
        if (player == null || inv == null) return;
        for (int i = 0; i < inv.getSize(); i++) {
            if (i >= 45) continue;
            ItemStack it = inv.getItem(i);
            if (ItemUtil.isAir(it)) continue;
            Map<Integer, ItemStack> left = player.getInventory().addItem(it);
            left.values().forEach(x -> player.getWorld().dropItemNaturally(player.getLocation(), x));
            inv.setItem(i, null);
        }
    }

    private String findCategory(Material mat) {
        var worth = plugin.getConfigManager().worth();
        ConfigurationSection type = worth.getConfigurationSection("TYPE");
        if (type != null) {
            for (String category : type.getKeys(false)) {
                if (worth.contains("TYPE." + category + "." + mat.name())) return category;
            }
        }
        return "BLOCKS";
    }

    private String normalizeCategory(String category) {
        if (category == null) return "BLOCKS";
        String c = category.toUpperCase(Locale.ROOT).replace('-', '_');
        if (c.equals("POTION")) return "POTIONS";
        if (c.equals("ARMOR_AND_TOOL") || c.equals("ARMOR_AND_TOOLS")) return "ARMOR_AND_TOOLS";
        return c;
    }

    private List<Long> levels() {
        List<Long> out = new java.util.ArrayList<>();
        for (Object o : plugin.getConfigManager().menus().getList("PROGRESS-MENU.LEVEL", java.util.Collections.emptyList())) {
            if (o instanceof Number n) out.add(n.longValue());
            else {
                try { out.add(Long.parseLong(String.valueOf(o).trim())); } catch (Exception ignored) {}
            }
        }
        return out;
    }

    private int levelFor(double earned) {
        int lvl = 0;
        for (long threshold : levels()) if (earned >= threshold) lvl++;
        return lvl;
    }

    private double multiplierValue(int lvl) {
        return 1.0 + (Math.max(0, lvl) * 0.02);
    }

    private double multiplierForCategory(String category, double earned) {
        if (!plugin.getConfigManager().config().getBoolean("SETTINGS.SELL-MULTIPLIER", true)) return 1.0;
        return multiplierValue(levelFor(earned));
    }

    private void notifyLevelUps(Player player, Map<String, Double> beforeByCat, Map<String, Double> addedByCat) {
        if (!plugin.getConfigManager().config().getBoolean("SETTINGS.SELL-MULTIPLIER", true)) return;
        List<String> tpl = plugin.getConfigManager().messages().getStringList("SELL-MULTIPLIER.LEVEL-UP");
        if (tpl == null || tpl.isEmpty()) return;
        boolean played = false;
        for (var e : addedByCat.entrySet()) {
            String cat = normalizeCategory(e.getKey());
            double before = beforeByCat.getOrDefault(cat, 0.0);
            double after = before + e.getValue();
            int oldLvl = levelFor(before);
            int newLvl = levelFor(after);
            if (newLvl <= oldLvl) continue;
            Map<String, String> ph = Map.of(
                    "category", cat,
                    "level", String.valueOf(newLvl),
                    "multiplier", String.format(Locale.US, "%.2f", multiplierValue(newLvl))
            );
            for (String line : tpl) player.sendMessage(TextUtil.apply(line, ph));
            played = true;
        }
        if (played) SoundUtil.play(plugin, player, "SELL.SOUND");
    }

    public double getCategoryEarned(Player player, String category) {
        String cat = normalizeCategory(category);
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT earned FROM sell_multipliers WHERE uuid=? AND category=?")) {
            ps.setString(1, player.getUniqueId().toString());
            ps.setString(2, cat);
            try (var rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble(1);
            }
        } catch (Exception ignored) {}
        return 0.0;
    }

    public void addCategoryEarned(Player player, String category, double amount) {
        if (amount <= 0) return;
        String cat = normalizeCategory(category);
        String sql = "INSERT INTO sell_multipliers(uuid, category, earned) VALUES(?,?,?) " +
                "ON CONFLICT(uuid,category) DO UPDATE SET earned=earned+excluded.earned";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, player.getUniqueId().toString());
            ps.setString(2, cat);
            ps.setDouble(3, amount);
            ps.executeUpdate();
        } catch (Exception e) {
            try (PreparedStatement up = plugin.getDatabaseManager().getConnection().prepareStatement(
                    "UPDATE sell_multipliers SET earned=earned+? WHERE uuid=? AND category=?")) {
                up.setDouble(1, amount); up.setString(2, player.getUniqueId().toString()); up.setString(3, cat);
                int changed = up.executeUpdate();
                if (changed == 0) {
                    try (PreparedStatement ins = plugin.getDatabaseManager().getConnection().prepareStatement(
                            "INSERT INTO sell_multipliers(uuid, category, earned) VALUES(?,?,?)")) {
                        ins.setString(1, player.getUniqueId().toString()); ins.setString(2, cat); ins.setDouble(3, amount);
                        ins.executeUpdate();
                    } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {}
        }
    }

    private double getMoneyMade(Player player) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT moneyMade FROM profiles WHERE uuid=?")) {
            ps.setString(1, player.getUniqueId().toString());
            try (var rs = ps.executeQuery()) { if (rs.next()) return rs.getDouble(1); }
        } catch (Exception ignored) {}
        return 0;
    }

    private void updateMoneyMade(Player player, double amount) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "UPDATE profiles SET moneyMade=COALESCE(moneyMade,0)+? WHERE uuid=?")) {
            ps.setDouble(1, amount);
            ps.setString(2, player.getUniqueId().toString());
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    private void recordHistory(Player player, Map<Material, Integer> sold) {
        String insertConflict = "INSERT INTO sell_history(uuid, material, amount, price) VALUES(?,?,?,?) " +
                "ON CONFLICT(uuid,material) DO UPDATE SET amount=amount+excluded.amount, price=price+excluded.price";
        for (Map.Entry<Material, Integer> e : sold.entrySet()) {
            double w = plugin.getEconomyManager().worthOf(e.getKey()) * e.getValue();
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(insertConflict)) {
                ps.setString(1, player.getUniqueId().toString());
                ps.setString(2, e.getKey().name());
                ps.setInt(3, e.getValue());
                ps.setDouble(4, w);
                ps.executeUpdate();
            } catch (SQLException ex) {
                try (PreparedStatement up = plugin.getDatabaseManager().getConnection().prepareStatement(
                        "UPDATE sell_history SET amount=amount+?, price=price+? WHERE uuid=? AND material=?")) {
                    up.setInt(1, e.getValue()); up.setDouble(2, w); up.setString(3, player.getUniqueId().toString()); up.setString(4, e.getKey().name());
                    int changed = up.executeUpdate();
                    if (changed == 0) {
                        try (PreparedStatement ins = plugin.getDatabaseManager().getConnection().prepareStatement(
                                "INSERT INTO sell_history(uuid, material, amount, price) VALUES(?,?,?,?)")) {
                            ins.setString(1, player.getUniqueId().toString()); ins.setString(2, e.getKey().name());
                            ins.setInt(3, e.getValue()); ins.setDouble(4, w); ins.executeUpdate();
                        } catch (SQLException ignored) {}
                    }
                } catch (SQLException ignored) {}
            }
        }
    }
}
