package com.donutcore.teams;

import com.donutcore.DonutCore;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TeamMenuListenerSupport implements Listener {
    private final DonutCore plugin;
    private final TeamManager teams;
    private final TeamMenuManager menus;
    private final Map<UUID, String> teamSearchMode = new ConcurrentHashMap<>();

    public TeamMenuListenerSupport(DonutCore plugin, TeamManager teams, TeamMenuManager menus) {
        this.plugin = plugin; this.teams = teams; this.menus = menus;
    }

    public void handle(Player player, String holderId, String action) {
        if (holderId.equals("team:main")) {
            if (action.equals("REFRESH")) { menus.openTeam(player); return; }
            if (action.equals("HOME")) {
                var t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM","&cNo team."))); return; }
                var loc = teams.getHome(t);
                if (loc == null) player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM-HOME","&7No team home.")));
                else { player.closeInventory(); if (plugin.getTeleportUtil()!=null) plugin.getTeleportUtil().teleport(player, loc, "TEAM-HOME"); else player.teleport(loc); }
                return;
            }
            if (action.equals("PVP")) {
                var t = teams.getTeamByMember(player.getUniqueId());
                if (t == null || !player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER","&cNot leader."))); return; }
                try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("UPDATE teams SET pvp=? WHERE id=?")) {
                    ps.setBoolean(1, !t.pvp); ps.setString(2, t.id); ps.executeUpdate();
                } catch (Exception ignored) {}
                menus.openTeam(player);
                return;
            }
            if (action.startsWith("MEMBER:")) {
                try { menus.openEditMember(player, UUID.fromString(action.substring(7))); } catch (Exception ignored) {}
            }
            if (action.equals("SEARCH")) {
                var team = teams.getTeamByMember(player.getUniqueId());
                teamSearchMode.put(player.getUniqueId(), team != null ? team.id : "");
                player.closeInventory();
                player.sendMessage(TextUtil.color("&#6BF18DTeam Search&7: Type the player name in chat to search team members."));
                return;
            }
            return;
        }
        if (holderId.startsWith("team:edit:")) {
            UUID target = UUID.fromString(holderId.substring("team:edit:".length()));
            var t = teams.getTeamByMember(player.getUniqueId());
            if (t == null) return;
            if (action.equals("BACK")) { menus.openTeam(player); return; }
            if (action.equals("KICK")) {
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER","&cNot leader."))); return; }
                if (target.equals(player.getUniqueId())) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.CANT-KICK-SELF","&cCan't kick self."))); return; }
                teams.removeMember(t.id, target);
                OfflinePlayer op = Bukkit.getOfflinePlayer(target);
                player.sendMessage(TextUtil.apply(plugin.msg("TEAM.KICK-SUCCESS","Kicked."), java.util.Map.of("player", op.getName()==null?"Player":op.getName())));
                if (op.isOnline() && op.getPlayer()!=null) op.getPlayer().sendMessage(TextUtil.color(plugin.msg("TEAM.KICKED-FROM-TEAM","Kicked.")));
                menus.openTeam(player);
                return;
            }
            if (action.startsWith("TOGGLE:")) {
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER","&cNot leader."))); return; }
                String which = action.substring(7);
                String col = switch (which) { case "home" -> "membersEditHome"; case "mates" -> "membersEditTeammates"; case "pvp" -> "membersEditPvp"; case "visit" -> "membersEditVisitHome"; case "chat" -> "membersEditChat"; default -> null; };
                if (col != null) toggleFlag(t.id, col, target);
                menus.openEditMember(player, target);
            }
        }
    }

    @EventHandler
    public void onChat(PlayerChatEvent event) {
        Player player = event.getPlayer();
        String teamId = teamSearchMode.get(player.getUniqueId());
        if (teamId == null || teamId.isEmpty()) return;
        event.setCancelled(true);
        teamSearchMode.remove(player.getUniqueId());
        String query = event.getMessage().toLowerCase(java.util.Locale.ROOT);
        var t = teams.getTeamById(teamId);
        if (t == null) { player.sendMessage(TextUtil.color("&cTeam not found.")); return; }
        List<UUID> members = new ArrayList<>();
        for (String s : t.members) {
            try { members.add(UUID.fromString(s)); } catch (Exception ignored) {}
        }
        Inventory inv = MenuUtil.create(null, 54, TextUtil.color("&8🔍 ᴛᴇᴀᴍ ᴍᴇᴍʙᴇʀ ᴘʟᴀʏᴇʀ"));
        int slot = 0;
        for (UUID u : members) {
            if (slot >= 45) break;
            OfflinePlayer op = Bukkit.getOfflinePlayer(u);
            String name = op.getName() == null ? u.toString().substring(0, 8) : op.getName();
            if (!name.toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
            boolean online = op.isOnline();
            String sym = online ? "&#6BF18D■" : "&4■";
            ItemStack head = ItemUtil.playerHead(op, sym + " &f" + name, java.util.List.of("&7" + (online ? "Online" : "Offline")), Map.of());
            inv.setItem(slot, head);
            slot++;
        }

        for (int i = slot; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null || inv.getItem(i).getType() == Material.AIR) {
                inv.setItem(i, ItemUtil.build("BLACK_STAINED_GLASS_PANE", " ", java.util.List.of(), Map.of()));
            }
        }
        player.openInventory(inv);
    }

    private void toggleFlag(String teamId, String column, UUID target) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT " + column + " FROM teams WHERE id=?")) {
            ps.setString(1, teamId);
            try (var rs = ps.executeQuery()) {
                String val = "";
                if (rs.next()) val = rs.getString(1) == null ? "" : rs.getString(1);
                java.util.List<String> list = new java.util.ArrayList<>();
                for (String s : val.split(",")) if (!s.isBlank()) list.add(s.trim());
                boolean had = list.removeIf(s -> s.equalsIgnoreCase(target.toString()));
                if (!had) list.add(target.toString());
                String joined = String.join(",", list);
                try (PreparedStatement up = plugin.getDatabaseManager().getConnection().prepareStatement("UPDATE teams SET " + column + "=? WHERE id=?")) {
                    up.setString(1, joined); up.setString(2, teamId); up.executeUpdate();
                }
            }
        } catch (Exception ignored) {}
    }
}
