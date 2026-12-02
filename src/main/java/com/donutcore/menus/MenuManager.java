package com.donutcore.menus;

import com.donutcore.DonutCore;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;
import java.util.Locale;

public final class MenuManager implements Listener, CommandExecutor {
    private final DonutCore plugin;
    private final Map<UUID, PendingPurchase> pendingPurchases = new HashMap<>();
    private final Set<UUID> navigatingSell = new HashSet<>();

    public static final class PendingPurchase {
        public final String menuPath;
        public final String itemKey;
        public int quantity = 1;
        public PendingPurchase(String menuPath, String itemKey) { this.menuPath = menuPath; this.itemKey = itemKey; }
    }

    public MenuManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public static final class MenuHolder implements InventoryHolder {
        private final String id;
        private final Map<Integer, String> actions = new HashMap<>();
        public MenuHolder(String id) { this.id = id; }
        public String id() { return id; }
        public Map<Integer, String> actions() { return actions; }
        @Override public Inventory getInventory() { return null; }
    }

    private FileConfiguration menus() { return plugin.getConfigManager().menus(); }
    private FileConfiguration settings() { return plugin.getConfigManager().playerSettings(); }

    private void openConfiguredSections(Player player, String menuId, String titlePath, String sizePath, String buttonsPath) {
        FileConfiguration m = menus();
        String title = m.getString(titlePath, "&8Menu");
        int size = m.getInt(sizePath, 27);
        MenuHolder holder = new MenuHolder(menuId);
        Inventory inv = MenuUtil.create(holder, size, title);
        ConfigurationSection buttons = m.getConfigurationSection(buttonsPath);
        if (buttons != null) {
            for (String key : buttons.getKeys(false)) {
                String p = buttonsPath + "." + key;
                int slot = m.getInt(p + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                String mat = m.getString(p + ".MATERIAL", "BARRIER");
                String name = m.getString(p + ".NAME", m.getString(p + ".DISPLAY-NAME", key));
                List<String> lore = m.getStringList(p + ".LORE");
                inv.setItem(slot, ItemUtil.build(mat, name, lore, Map.of()));
                holder.actions.put(slot, key);
            }
        }
        player.openInventory(inv);
    }

    public void openHomes(Player player) {
        FileConfiguration m = menus();
        String path = "HOME-MENU";
        MenuHolder holder = new MenuHolder("homes");
        Inventory inv = MenuUtil.create(holder, m.getInt(path + ".SIZE", 36), m.getString(path + ".TITLE", "&8Homes"));

        var team = plugin.getTeamManager().getTeamByMember(player.getUniqueId());
        boolean hasTeam = team != null;
        boolean hasTeamHome = hasTeam && plugin.getTeamManager().getHome(team) != null;

        String teamTeleport = path + ".TEAM_HOME.TELEPORT";
        int teamSlot = m.getInt(teamTeleport + ".SLOT", 10);
        if (teamSlot >= 0 && teamSlot < inv.getSize()) {
            String state = !hasTeam ? "NO_TEAM" : (!hasTeamHome ? "NO_HOME" : "HAS_HOME");
            inv.setItem(teamSlot, ItemUtil.build(
                    m.getString(teamTeleport + ".MATERIALS." + state, "RED_BANNER"),
                    m.getString(teamTeleport + ".DISPLAY_NAME." + state, "&cTeam Home"),
                    List.of(m.getString(teamTeleport + ".LORE." + state, "&fYou don't have a team.")),
                    Map.of()));
            holder.actions.put(teamSlot, "TEAM_HOME_TELEPORT");
        }
        String teamSave = path + ".TEAM_HOME.SAVE";
        int saveSlot = m.getInt(teamSave + ".SLOT", 19);
        if (saveSlot >= 0 && saveSlot < inv.getSize()) {
            String state = !hasTeam ? "NO_TEAM" : (!hasTeamHome ? "NO_HOME" : "HAS_HOME");
            inv.setItem(saveSlot, ItemUtil.build(
                    m.getString(teamSave + ".MATERIALS." + state, "RED_DYE"),
                    m.getString(teamSave + ".DISPLAY_NAME." + state, "&cTeam Home"),
                    List.of(m.getString(teamSave + ".LORE." + state, "&fClick to create a team home.")),
                    Map.of()));
            holder.actions.put(saveSlot, "TEAM_HOME_SAVE");
        }

        int maxHomes = plugin.getHomesManager().getMaxHomes(player);
        ConfigurationSection teleport = m.getConfigurationSection(path + ".TELEPORT");
        if (teleport != null) {
            for (String key : teleport.getKeys(false)) {
                String hp = path + ".TELEPORT." + key;
                int slot = m.getInt(hp + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                int idx = plugin.getHomesManager().parseSlot(key);
                boolean permitted = idx >= 1 && idx <= maxHomes;
                var loc = idx > 0 ? plugin.getHomesManager().getHome(player.getUniqueId(), idx) : null;
                boolean used = loc != null && loc.getWorld() != null;
                String state = !permitted ? "NO-PERMISSION" : (used ? "USED" : "NO-USED");
                String matKey = !permitted ? "TELEPORT-NO-PERMISSION-MATERIAL" : (used ? "TELEPORT-USED-MATERIAL" : "TELEPORT-NO-USED-MATERIAL");
                String mat = m.getString(path + "." + matKey, used ? "LIGHT_BLUE_BED" : "LIGHT_GRAY_BED");
                String name = m.getString(hp + ".DISPLAY-NAME." + state, key);
                String lore = m.getString(hp + ".LORE." + state, "");
                inv.setItem(slot, ItemUtil.build(mat, name, List.of(lore), Map.of()));
                holder.actions.put(slot, "HOME_TELEPORT:" + key);
            }
        }
        ConfigurationSection create = m.getConfigurationSection(path + ".CREATE");
        if (create != null) {
            for (String key : create.getKeys(false)) {
                String hp = path + ".CREATE." + key;
                int slot = m.getInt(hp + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                int idx = plugin.getHomesManager().parseSlot(key);
                boolean permitted = idx >= 1 && idx <= maxHomes;
                var loc = idx > 0 ? plugin.getHomesManager().getHome(player.getUniqueId(), idx) : null;
                boolean used = loc != null && loc.getWorld() != null;
                String state = !permitted ? "NO-PERMISSION" : (used ? "USED" : "NO-USED");
                String matKey = !permitted ? "CREATE-NO-PERMISSION-MATERIAL" : (used ? "CREATE-USED-MATERIAL" : "CREATE-NO-USED-MATERIAL");
                String mat = m.getString(path + "." + matKey, used ? "BLUE_DYE" : "GRAY_DYE");
                String name = m.getString(hp + ".DISPLAY-NAME." + state, key);
                String lore = m.getString(hp + ".LORE." + state, "");
                inv.setItem(slot, ItemUtil.build(mat, name, List.of(lore), Map.of()));
                holder.actions.put(slot, "HOME_CREATE:" + key);
            }
        }
        player.openInventory(inv);
    }

    public void openSettings(Player player) {
        FileConfiguration m = menus();
        String path = "SETTINGS-MENU";
        MenuHolder holder = new MenuHolder("settings");
        Inventory inv = MenuUtil.create(holder, m.getInt(path + ".SIZE", 54), m.getString(path + ".TITLE", "&8Settings"));
        ConfigurationSection buttons = m.getConfigurationSection(path + ".BUTTONS");
        if (buttons != null) {
            for (String key : buttons.getKeys(false)) {
                String bp = path + ".BUTTONS." + key;
                int slot = m.getInt(bp + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                String settingKey = settingKey(key);
                boolean enabled = settings().getBoolean(player.getUniqueId() + "." + settingKey, settingDefault(key));
                Map<String, String> ph = Map.of("status", enabled ? "&#6BF18DEnabled" : "&cDisabled");
                inv.setItem(slot, ItemUtil.build(
                        m.getString(bp + ".MATERIAL", "PAPER"),
                        m.getString(bp + ".DISPLAY-NAME", key),
                        m.getStringList(bp + ".LORE"),
                        ph));
                holder.actions.put(slot, "SETTING:" + key);
            }
        }
        player.openInventory(inv);
    }

    public static String settingKey(String buttonKey) {
        return switch (buttonKey) {
            case "SCOREBOARD_VISIBILITY" -> "showScoreboard";
            case "TP_AUTO" -> "TPAUTO";
            default -> buttonKey;
        };
    }

    public static boolean settingDefault(String buttonKey) {
        return switch (buttonKey) {
            case "TPA_CONFIRM_MENUS", "PAY_CONFIRM_MENUS", "TP_AUTO",
                 "DISABLE_MOB_SPAWN", "DISABLE_PHANTOM_SPAWN" -> false;
            default -> true;
        };
    }

    public void openStats(Player viewer, String targetName) {
        FileConfiguration m = menus();
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
        String username = target.getName() == null ? targetName : target.getName();
        Map<String, String> values = readStats(target, username);
        MenuHolder holder = new MenuHolder("stats");
        Inventory inv = MenuUtil.create(holder, m.getInt("STATS-MENU.SIZE", 36),
                m.getString("STATS-MENU.TITLE", "&8{username} Stats").replace("{username}", username));
        ConfigurationSection buttons = m.getConfigurationSection("STATS-MENU.BUTTONS");
        if (buttons != null) {
            for (String key : buttons.getKeys(false)) {
                String p = "STATS-MENU.BUTTONS." + key;
                int slot = m.getInt(p + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                Map<String, String> ph = new HashMap<>(values);
                ph.put("value", values.getOrDefault(key, "0"));
                inv.setItem(slot, ItemUtil.build(m.getString(p + ".MATERIAL", "PAPER"),
                        m.getString(p + ".DISPLAY-NAME", key), m.getStringList(p + ".LORE"), ph));
            }
        }
        viewer.openInventory(inv);
    }

    private Map<String, String> readStats(OfflinePlayer player, String username) {
        Map<String, String> out = new HashMap<>();
        for (String k : List.of("MONEY","SHARDS","KILLS","DEATHS","PLAYTIME","BLOCKS_PLACED","BLOCKS_BROKEN","MOBS_KILLED","KILL_STREAK","HIGHEST_KILL_STREAK","MONEY_SPENT","MONEY_MADE")) out.put(k, "0");
        String sql = "SELECT * FROM profiles WHERE uuid=? OR username=? LIMIT 1";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, player.getUniqueId().toString());
            ps.setString(2, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    out.put("MONEY", plugin.formatMenuNumber(rs.getDouble("money")));
                    out.put("SHARDS", String.valueOf(rs.getInt("shards")));
                    out.put("KILLS", String.valueOf(rs.getInt("kills")));
                    out.put("DEATHS", String.valueOf(rs.getInt("deaths")));
                    out.put("PLAYTIME", String.valueOf(rs.getInt("playtime")));
                    out.put("BLOCKS_PLACED", String.valueOf(rs.getInt("blocksPlaced")));
                    out.put("BLOCKS_BROKEN", String.valueOf(rs.getInt("blocksBroken")));
                    out.put("MOBS_KILLED", String.valueOf(rs.getInt("mobsKilled")));
                    out.put("KILL_STREAK", String.valueOf(rs.getInt("killStreak")));
                    out.put("HIGHEST_KILL_STREAK", String.valueOf(rs.getInt("highestKillStreak")));
                    out.put("MONEY_SPENT", plugin.formatMenuNumber(rs.getDouble("moneySpent")));
                    out.put("MONEY_MADE", plugin.formatMenuNumber(rs.getDouble("moneyMade")));
                }
            }
        } catch (Exception e) {
            plugin.getLogger().fine("Stats read failed for " + username + ": " + e.getMessage());
        }
        return out;
    }

    public void openServerInfo(Player player) { openConfiguredSections(player, "serverinfo", "SERVER-INFO-MENU.TITLE", "SERVER-INFO-MENU.SIZE", "SERVER-INFO-MENU.BUTTONS"); }
    public void openRules(Player player) { openConfiguredSections(player, "rules", "RULES-MENU.TITLE", "RULES-MENU.SIZE", "RULES-MENU.BUTTONS"); }
    public void openMedia(Player player) {
        FileConfiguration m = menus();
        MenuHolder holder = new MenuHolder("media");
        Inventory inv = MenuUtil.create(holder, m.getInt("MEDIA-MENU.SIZE", 27), m.getString("MEDIA-MENU.TITLE", "&8Media"));
        String p = "MEDIA-MENU.MEDIA-BUTTON";
        int slot = m.getInt(p + ".SLOT", 13);
        if (slot >= 0 && slot < inv.getSize()) {
            inv.setItem(slot, ItemUtil.build(m.getString(p + ".MATERIAL", "PINK_DYE"),
                    m.getString(p + ".DISPLAY-NAME", "&dMedia Rank"), m.getStringList(p + ".LORE"), Map.of()));
        }
        SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
        player.openInventory(inv);
    }

    public void openLeaderboards(Player player) {
        openConfiguredSections(player, "leaderboards", "LEADERBOARDS-MENU.TITLE", "LEADERBOARDS-MENU.SIZE", "LEADERBOARDS-MENU.BUTTONS");
    }

    public void openPurchase(Player player, String menuPath, String itemKey) {
        FileConfiguration m = menus();
        FileConfiguration s = plugin.getConfigManager().shop();
        ConfigurationSection item = s.getConfigurationSection(menuPath + "." + itemKey);
        if (item == null) return;
        String title = m.getString("PURCHASE-SHOP-MENU.TITLE", "&8Confirmation");
        int size = m.getInt("PURCHASE-SHOP-MENU.SIZE", 27);
        MenuHolder holder = new MenuHolder("purchase:" + menuPath + ":" + itemKey);
        Inventory inv = MenuUtil.create(holder, size, title);
        pendingPurchases.put(player.getUniqueId(), new PendingPurchase(menuPath, itemKey));
        renderPurchase(player, inv, holder, menuPath, itemKey);
        player.openInventory(inv);
    }

    private void renderPurchase(Player player, Inventory inv, MenuHolder holder, String menuPath, String itemKey) {
        inv.clear();
        holder.actions().clear();
        FileConfiguration m = menus();
        FileConfiguration s = plugin.getConfigManager().shop();
        ConfigurationSection item = s.getConfigurationSection(menuPath + "." + itemKey);
        if (item == null) return;
        PendingPurchase pp = pendingPurchases.get(player.getUniqueId());
        int qty = pp == null ? 1 : pp.quantity;
        String currency = item.getString("CURRENCY", s.getString(menuPath + ".CURRENCY", "MONEY"));
        double per = item.getDouble("PRICE-PER-UNIT", item.getDouble("PRICE", 0));
        double total = per * qty;
        Map<String, String> ph = Map.of("price", plugin.getEconomyManager().format(total), "amount", plugin.getEconomyManager().format(total));

        int mainSlot = m.getInt("PURCHASE-SHOP-MENU.BUTTONS.MAIN.SLOT", 13);
        if (mainSlot >= 0 && mainSlot < inv.getSize()) {
            List<String> lore = new ArrayList<>();
            String l = m.getString("PURCHASE-SHOP-MENU.BUTTONS.MAIN.LORE.MONEY", "&fBuy: ${price}");
            if ("SHARD".equalsIgnoreCase(currency) || "SHARDS".equalsIgnoreCase(currency)) l = m.getString("PURCHASE-SHOP-MENU.BUTTONS.MAIN.LORE.SHARD", l);
            lore.add(TextUtil.apply(l, ph));
            String mat = item.getString("MATERIAL", "STONE");
            var stack = ItemUtil.build(mat, item.getString("DISPLAY-NAME", itemKey), lore, ph);
            stack.setAmount(Math.max(1, Math.min(64, qty)));
            inv.setItem(mainSlot, stack);
            holder.actions().put(mainSlot, "MAIN");
        }
        int cancel = m.getInt("PURCHASE-SHOP-MENU.BUTTONS.CANCEL.SLOT", 21);
        if (cancel >= 0 && cancel < inv.getSize()) {
            inv.setItem(cancel, ItemUtil.build(m.getString("PURCHASE-SHOP-MENU.BUTTONS.CANCEL.MATERIAL", "RED_STAINED_GLASS_PANE"),
                    m.getString("PURCHASE-SHOP-MENU.BUTTONS.CANCEL.NAME", "&cCancel"),
                    Collections.singletonList(m.getString("PURCHASE-SHOP-MENU.BUTTONS.CANCEL.LORE", "&fClick to cancel")), Map.of()));
            holder.actions().put(cancel, "CANCEL");
        }
        int confirm = m.getInt("PURCHASE-SHOP-MENU.BUTTONS.CONFIRM.SLOT", 23);
        if (confirm >= 0 && confirm < inv.getSize()) {
            inv.setItem(confirm, ItemUtil.build(m.getString("PURCHASE-SHOP-MENU.BUTTONS.CONFIRM.MATERIAL", "LIME_STAINED_GLASS_PANE"),
                    m.getString("PURCHASE-SHOP-MENU.BUTTONS.CONFIRM.NAME", "&#6BF18DConfirm"),
                    Collections.singletonList(m.getString("PURCHASE-SHOP-MENU.BUTTONS.CONFIRM.LORE", "&fClick to buy")), Map.of()));
            holder.actions().put(confirm, "CONFIRM");
        }
        ConfigurationSection add = m.getConfigurationSection("PURCHASE-SHOP-MENU.BUTTONS.QUANTITY_ADJUST.ADD");
        if (add != null) {
            String mat = m.getString("PURCHASE-SHOP-MENU.BUTTONS.QUANTITY_ADJUST.ADD.MATERIAL", "LIME_STAINED_GLASS_PANE");
            for (String k : add.getKeys(false)) {
                if (k.equals("MATERIAL")) continue;
                int slot = add.getInt(k + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                inv.setItem(slot, ItemUtil.build(mat, add.getString(k + ".NAME", k), List.of(), Map.of()));
                holder.actions().put(slot, "QTY:" + add.getInt(k + ".INCREMENT", 1));
            }
        }
        ConfigurationSection rem = m.getConfigurationSection("PURCHASE-SHOP-MENU.BUTTONS.QUANTITY_ADJUST.REMOVE");
        if (rem != null) {
            String mat = m.getString("PURCHASE-SHOP-MENU.BUTTONS.QUANTITY_ADJUST.REMOVE.MATERIAL", "RED_STAINED_GLASS_PANE");
            for (String k : rem.getKeys(false)) {
                if (k.equals("MATERIAL")) continue;
                int slot = rem.getInt(k + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                inv.setItem(slot, ItemUtil.build(mat, rem.getString(k + ".NAME", k), List.of(), Map.of()));
                holder.actions().put(slot, "QTY:-" + rem.getInt(k + ".DECREMENT", 1));
            }
        }
    }

    @EventHandler
    public void onDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;

        if (holder.id().equals("sell")) {
            for (int slot : event.getRawSlots()) {
                if (slot >= 27) { event.setCancelled(true); return; }
            }
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (holder.id().equals("sell")) {
            if (event.getClickedInventory() == event.getView().getTopInventory()) {
                if (event.getSlot() >= 27) {
                    event.setCancelled(true);
                    SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
                }
            }
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        String action = holder.actions.get(event.getSlot());
        if (action == null) return;
        String up = action.toUpperCase(java.util.Locale.ROOT);
        if (up.contains("PAGE") || up.equals("NEXT") || up.equals("BACK") || up.equals("PREV") || up.equals("PREVIOUS") || up.equals("FIRST") || up.equals("LAST")) {
            SoundUtil.play(plugin, player, "MENUS.PAGE-TURN");
        } else {
            SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
        }

        if (holder.id().equals("settings") && action.startsWith("SETTING:")) {
            String key = action.substring("SETTING:".length());
            String settingKey = settingKey(key);
            String path = player.getUniqueId() + "." + settingKey;
            settings().set(path, !settings().getBoolean(path, settingDefault(key)));
            plugin.getConfigManager().savePlayerSettings();
            openSettings(player);
            return;
        }
        if (holder.id().equals("serverinfo")) {
            if ("RULES".equalsIgnoreCase(action)) openRules(player);
            else if ("SETTINGS".equalsIgnoreCase(action)) openSettings(player);
            else if ("RTP".equalsIgnoreCase(action)) plugin.getRtpManager().openMenu(player);
            else if ("LEADERBOARDS".equalsIgnoreCase(action)) openLeaderboards(player);
            else if ("SHARDS".equalsIgnoreCase(action)) plugin.getSpawnManager().openAfkMenu(player);
            return;
        }
        if (holder.id().equals("homes")) {
            plugin.getEconomyManager().ensureProfile(player);
            if (action.startsWith("HOME_CREATE:")) {
                int slot = plugin.getHomesManager().parseSlot(action.substring("HOME_CREATE:".length()));
                if (slot >= 1 && slot <= plugin.getHomesManager().getMaxHomes(player)) {
                    var existing = plugin.getHomesManager().getHome(player.getUniqueId(), slot);
                    if (existing != null) {
                        plugin.getHomesManager().deleteHome(player.getUniqueId(), slot);
                        player.sendMessage(TextUtil.color(plugin.msg("HOME.DELETED", "&7Home deleted")));
                    } else {
                        plugin.getHomesManager().setHome(player.getUniqueId(), slot, player.getLocation());
                        player.sendMessage(TextUtil.color(plugin.msg("HOME.SET", "&7Home set")));
                    }
                    openHomes(player);
                } else {
                    player.sendMessage(TextUtil.color(plugin.msg("HOME.NO-PERMISSION", "&cYou do not have permission to access this home slot.")));
                }
            } else if (action.startsWith("HOME_TELEPORT:")) {
                int slot = plugin.getHomesManager().parseSlot(action.substring("HOME_TELEPORT:".length()));
                var loc = slot > 0 ? plugin.getHomesManager().getHome(player.getUniqueId(), slot) : null;
                if (loc == null || loc.getWorld() == null) player.sendMessage(TextUtil.color("&cNo home set."));
                else { player.closeInventory(); if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, loc, "HOME"); else { player.teleport(loc); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); } }
            } else if (action.equals("TEAM_HOME_TELEPORT")) {
                var team = plugin.getTeamManager().getTeamByMember(player.getUniqueId());
                var loc = plugin.getTeamManager().getHome(team);
                if (team == null) player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team.")));
                else if (loc == null) player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM-HOME", "&7Your team does not have a home.")));
                else { player.closeInventory(); if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, loc, "TEAM-HOME"); else { player.teleport(loc); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); } }
            } else if (action.equals("TEAM_HOME_SAVE")) {
                var team = plugin.getTeamManager().getTeamByMember(player.getUniqueId());
                if (team == null) player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team.")));
                else if (!player.getUniqueId().toString().equalsIgnoreCase(team.leader)) player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER", "&cYou are not the leader.")));
                else { plugin.getTeamManager().setHome(team.id, player.getLocation()); player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-HOME-SET", "&7Team home set"))); openHomes(player); }
            }
            return;
        }
        if (holder.id().equals("rtp") && action.startsWith("RTP:")) {
            player.closeInventory();
            plugin.getRtpManager().teleportFromMenu(player, action.substring(4));
            return;
        }
        if (holder.id().equals("shop_categories") && action.startsWith("CAT:")) {
            plugin.getShopManager().openCategory(player, action.substring(4));
            return;
        }
        if (holder.id().startsWith("shop_items:")) {
            if (action.equals("BACK") || action.equals("CANCEL")) {
                plugin.getShopManager().openCategories(player);
                return;
            }
            if (action.startsWith("ITEM:")) {
                String menuPath = holder.id().substring("shop_items:".length());
                openPurchase(player, menuPath, action.substring(5));
            }
            return;
        }
        if (holder.id().startsWith("purchase:")) {
            String[] parts = holder.id().split(":", 3);
            if (parts.length < 3) return;
            String menuPath = parts[1];
            String itemKey = parts[2];
            PendingPurchase pp = pendingPurchases.computeIfAbsent(player.getUniqueId(), k -> new PendingPurchase(menuPath, itemKey));
            if (action.equals("CANCEL") || action.equals("BACK")) {
                pendingPurchases.remove(player.getUniqueId());
                plugin.getShopManager().openCategoryPath(player, menuPath);
                return;
            }
            if (action.equals("CONFIRM")) {
                boolean ok = plugin.getShopManager().buy(player, menuPath, itemKey, pp.quantity);
                if (ok) renderPurchase(player, event.getView().getTopInventory(), holder, menuPath, itemKey);
                return;
            }
            if (action.startsWith("QTY:")) {
                try {
                    int delta = Integer.parseInt(action.substring(4));
                    pp.quantity = Math.max(1, Math.min(64, pp.quantity + delta));
                    renderPurchase(player, event.getView().getTopInventory(), holder, menuPath, itemKey);
                } catch (NumberFormatException ignored) {}
            }
            return;
        }
        if (holder.id().equals("leaderboards") && action != null) {
            plugin.getLeaderboardManager().openType(player, action);
            return;
        }
        if (holder.id().startsWith("progress:") && action.equals("BACK_SELL")) {
            SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
            plugin.getSellManager().openSellMenu(player);
            return;
        }
        if (holder.id().startsWith("leaderboard:")) {
            String type = holder.id().substring("leaderboard:".length());
            if (event.getSlot() == 45) openLeaderboards(player);
            else if (event.getSlot() == 53) plugin.getLeaderboardManager().openNext(player, type);
            return;
        }
        if ((holder.id().equals("spawn") || holder.id().equals("afk"))) {
            String menuPath = holder.id().equals("spawn") ? "SPAWN-MENU" : "AFK-MENU";
            if ("RANDOM".equals(action)) {
                player.closeInventory();
                plugin.getSpawnManager().teleportToConfigured(player, holder.id().equals("spawn") ? "SPAWN-LOCATION" : "AFK-LOCATION");
            } else if (action.startsWith("AREA:")) {
                player.closeInventory();
                plugin.getSpawnManager().teleportArea(player, menuPath, action.substring(5));
            }
            return;
        }
        if (holder.id().equals("billford")) {
            if ("TRADE".equals(action)) plugin.getBillfordManager().tryTrade(player);
            return;
        }
        if (holder.id().equals("sell")) {
            if ("CONFIRM".equals(action)) plugin.getSellManager().sellInventory(player, event.getView().getTopInventory());
            if ("CLOSE".equals(action)) { plugin.getSellManager().returnItems(player, event.getView().getTopInventory()); player.closeInventory(); }
            return;
        }
        if (holder.id().startsWith("team:")) {
            if (plugin.getTeamMenuListenerSupport() != null) plugin.getTeamMenuListenerSupport().handle(player, holder.id(), action);
            return;
        }
        if (holder.id().startsWith("confirm:")) {
            if ("CANCEL".equals(action)) {
                if (plugin.getConfirmManager() != null) plugin.getConfirmManager().clear(player.getUniqueId());
                player.closeInventory();
            } else if ("CONFIRM".equals(action)) {
                if (plugin.getConfirmManager() != null) plugin.getConfirmManager().confirm(player);
                player.closeInventory();
            }
            return;
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        if (holder.id().equals("sell") && event.getPlayer() instanceof Player player) {
            if (navigatingSell.remove(player.getUniqueId())) {
                plugin.getSellManager().returnItems(player, event.getView().getTopInventory());
            } else {
                plugin.getSellManager().sellInventory(player, event.getView().getTopInventory(), true);
            }
        }
        if (holder.id().startsWith("purchase:") && event.getPlayer() instanceof Player player) {
            pendingPurchases.remove(player.getUniqueId());
        }
        if (holder.id().startsWith("confirm:") && event.getPlayer() instanceof Player player) {
            if (plugin.getConfirmManager() != null) plugin.getConfirmManager().clear(player.getUniqueId());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "homes" -> openHomes(player);
            case "settings" -> openSettings(player);
            case "stats" -> openStats(player, args.length > 0 ? args[0] : player.getName());
            case "serverinfo", "menu" -> openServerInfo(player);
            case "rules" -> openRules(player);
            case "media" -> openMedia(player);
            case "leaderboard", "leaderboards", "lb" -> openLeaderboards(player);
            default -> { return false; }
        }
        return true;
    }
}
