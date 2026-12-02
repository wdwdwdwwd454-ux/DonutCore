package com.donutcore.teams;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.*;

public final class TeamMenuManager {
    private final DonutCore plugin;
    private final TeamManager teams;

    public TeamMenuManager(DonutCore plugin, TeamManager teams) {
        this.plugin = plugin;
        this.teams = teams;
    }

    public void openTeam(Player player) {
        TeamManager.TeamData team = teams.getTeamByMember(player.getUniqueId());
        if (team == null) {
            player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team. Type /team create (name) to create a team.")));
            return;
        }
        FileConfiguration m = plugin.getConfigManager().menus();
        String path = "TEAM-MENUS.TEAM";
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("team:main");
        Inventory inv = MenuUtil.create(holder, m.getInt(path + ".SIZE", 54), m.getString(path + ".TITLE", "&8Team"));
        List<UUID> members = new ArrayList<>();
        for (String s : team.members) {
            try { members.add(UUID.fromString(s)); } catch (Exception ignored) {}
        }
        int slot = 0;
        for (UUID u : members) {
            if (slot >= 45) break;
            OfflinePlayer op = Bukkit.getOfflinePlayer(u);
            String name = op.getName() == null ? u.toString().substring(0, 8) : op.getName();
            boolean online = op.isOnline();
            String sym = m.getString(path + ".PLAYER-BUTTON." + (online ? "ONLINE-SYMBOL" : "OFFLINE-SYMBOL"), online ? "&#6BF18D■" : "&4■");
            String display = sym + " &f" + name;
            String lore = m.getString(path + ".PLAYER-BUTTON.LORE", "&fClick to edit");
            inv.setItem(slot, ItemUtil.playerHead(op, display, List.of(lore), Map.of("player", name)));
            holder.actions().put(slot, "MEMBER:" + u);
            slot++;
        }
        addButton(inv, holder, path + ".SEARCH-BUTTON", "SEARCH");
        addButton(inv, holder, path + ".SORT-BUTTON", "SORT");

        String refPath = path + ".REFRESH-BUTTON";
        int refSlot = m.getInt(refPath + ".SLOT", 49);
        if (refSlot >= 0 && refSlot < inv.getSize()) {
            Map<String,String> ph = Map.of("team_name", team.name, "max_members", String.valueOf(plugin.getConfigManager().config().getInt("TEAM.LIMIT-MEMBERS", 10)));
            inv.setItem(refSlot, ItemUtil.build(m.getString(refPath + ".MATERIAL", "IRON_HELMET"),
                    m.getString(refPath + ".TITLE", "&#6BF18DTeam"), m.getStringList(refPath + ".LORE"), ph));
            holder.actions().put(refSlot, "REFRESH");
        }
        String homePath = path + ".HOME-BUTTON";
        int homeSlot = m.getInt(homePath + ".SLOT", 52);
        if (homeSlot >= 0 && homeSlot < inv.getSize()) {
            boolean hasHome = teams.getHome(team) != null;
            List<String> lore = List.of(m.getString(homePath + (hasHome ? ".HOME-LORE" : ".NO-HOME-LORE"), "&fHome"));
            inv.setItem(homeSlot, ItemUtil.build(m.getString(homePath + ".MATERIAL", "WHITE_BANNER"),
                    m.getString(homePath + ".TITLE", "&#6BF18DTeam Home"), lore, Map.of()));
            holder.actions().put(homeSlot, "HOME");
        }
        String pvpPath = path + ".PVP-BUTTON";
        int pvpSlot = m.getInt(pvpPath + ".SLOT", 53);
        if (pvpSlot >= 0 && pvpSlot < inv.getSize()) {
            String state = team.pvp ? m.getString(pvpPath + ".ON-STATE", "&#6BF18D&lON") : m.getString(pvpPath + ".OFF-STATE", "&c&lOFF");
            Map<String,String> ph = Map.of("state", state);
            inv.setItem(pvpSlot, ItemUtil.build(m.getString(pvpPath + ".MATERIAL", "IRON_SWORD"),
                    m.getString(pvpPath + ".TITLE", "&#6BF18DPVP"), List.of(m.getString(pvpPath + ".LORE", "&fCurrently: {state}")), ph));
            holder.actions().put(pvpSlot, "PVP");
        }
        player.openInventory(inv);
    }

    public void openEditMember(Player player, UUID targetUuid) {
        TeamManager.TeamData team = teams.getTeamByMember(player.getUniqueId());
        if (team == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cNo team."))); return; }
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetUuid);
        String targetName = target.getName() == null ? targetUuid.toString().substring(0,8) : target.getName();
        FileConfiguration m = plugin.getConfigManager().menus();
        String path = "TEAM-MENUS.TEAM-EDIT-MEMBER";
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("team:edit:" + targetUuid);
        String title = m.getString(path + ".TITLE", "&8Edit {player}").replace("{player}", targetName);
        Inventory inv = MenuUtil.create(holder, m.getInt(path + ".SIZE", 27), title);
        addMemberToggle(inv, holder, path + ".EDIT-HOME-BUTTON", "TOGGLE:home", team, targetUuid, "membersEditHome", targetName);
        addSimple(inv, holder, path + ".KICK-BUTTON", "KICK", Map.of("player", targetName));
        addMemberToggle(inv, holder, path + ".MANAGE-TEAMMATES-BUTTON", "TOGGLE:mates", team, targetUuid, "membersEditTeammates", targetName);
        addMemberToggle(inv, holder, path + ".PVP-BUTTON", "TOGGLE:pvp", team, targetUuid, "membersEditPvp", targetName);
        addMemberToggle(inv, holder, path + ".VISIT-HOME-BUTTON", "TOGGLE:visit", team, targetUuid, "membersEditVisitHome", targetName);
        addMemberToggle(inv, holder, path + ".TEAM-CHAT-BUTTON", "TOGGLE:chat", team, targetUuid, "membersEditChat", targetName);
        addSimple(inv, holder, path + ".BACK-BUTTON", "BACK", Map.of());
        player.openInventory(inv);
    }

    private void addMemberToggle(Inventory inv, MenuManager.MenuHolder holder, String path, String action, TeamManager.TeamData team, UUID target, String column, String targetName) {
        FileConfiguration m = plugin.getConfigManager().menus();
        int slot = m.getInt(path + ".SLOT", -1);
        if (slot < 0 || slot >= inv.getSize()) return;
        boolean on = hasFlag(team.id, column, target);
        String state = on ? m.getString(path + ".ON-STATE", "&#6BF18D&lON") : m.getString(path + ".OFF-STATE", "&c&lOFF");
        Map<String,String> ph = Map.of("player", targetName, "state", state);
        inv.setItem(slot, ItemUtil.build(m.getString(path + ".MATERIAL", "PAPER"), m.getString(path + ".TITLE", "Option"),
                m.getStringList(path + ".LORE"), ph));
        holder.actions().put(slot, action);
    }

    private boolean hasFlag(String teamId, String column, UUID target) {
        try (var ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT " + column + " FROM teams WHERE id=?")) {
            ps.setString(1, teamId);
            try (var rs = ps.executeQuery()) {
                if (rs.next()) {
                    String v = rs.getString(1);
                    if (v == null) return false;
                    for (String s : v.split(",")) if (s.trim().equalsIgnoreCase(target.toString())) return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void addSimple(Inventory inv, MenuManager.MenuHolder holder, String path, String action, Map<String,String> ph) {
        FileConfiguration m = plugin.getConfigManager().menus();
        int slot = m.getInt(path + ".SLOT", -1);
        if (slot < 0 || slot >= inv.getSize()) return;
        inv.setItem(slot, ItemUtil.build(m.getString(path + ".MATERIAL", "BARRIER"), m.getString(path + ".TITLE", "Button"),
                m.getStringList(path + ".LORE"), ph));
        holder.actions().put(slot, action);
    }

    private void addButton(Inventory inv, MenuManager.MenuHolder holder, String path, String action) {
        addSimple(inv, holder, path, action, Map.of());
    }
}
