package com.donutcore.teams;

import com.donutcore.DonutCore;
import com.donutcore.utils.LocationUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

public final class TeamManager {
    private final DonutCore plugin;
    private final Map<UUID, String> invites = new HashMap<>();

    public TeamManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public static final class TeamData {
        public String id;
        public String name;
        public String leader;
        public String home;
        public boolean pvp;
        public List<String> members = new ArrayList<>();
    }

    public TeamData getTeamByMember(UUID uuid) {
        String u = uuid.toString();
        String sql = "SELECT * FROM teams";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String members = rs.getString("members");
                String leader = rs.getString("leader");
                if (u.equalsIgnoreCase(leader) || containsMember(members, u)) {
                    return fromRs(rs);
                }
            }
        } catch (SQLException ignored) {}
        return null;
    }

    public TeamData getTeamByName(String name) {
        String sql = "SELECT * FROM teams WHERE lower(name)=lower(?) LIMIT 1";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return fromRs(rs);
            }
        } catch (SQLException ignored) {}
        return null;
    }

    public TeamData getTeamById(String id) {
        String sql = "SELECT * FROM teams WHERE id=? LIMIT 1";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return fromRs(rs);
            }
        } catch (SQLException ignored) {}
        return null;
    }

    private boolean containsMember(String members, String uuid) {
        if (members == null || members.isBlank()) return false;
        for (String part : members.split(",")) if (part.trim().equalsIgnoreCase(uuid)) return true;
        return false;
    }

    private TeamData fromRs(ResultSet rs) throws SQLException {
        TeamData t = new TeamData();
        t.id = rs.getString("id");
        t.name = rs.getString("name");
        t.leader = rs.getString("leader");
        t.home = rs.getString("home");
        try { t.pvp = rs.getBoolean("pvp"); } catch (Exception e) { t.pvp = false; }
        String members = rs.getString("members");
        if (members != null && !members.isBlank()) {
            for (String s : members.split(",")) if (!s.isBlank()) t.members.add(s.trim());
        }
        if (t.leader != null && t.members.stream().noneMatch(m -> m.equalsIgnoreCase(t.leader))) {
            t.members.add(0, t.leader);
        }
        return t;
    }

    public boolean createTeam(String name, UUID leader) {
        if (getTeamByMember(leader) != null) return false;
        if (getTeamByName(name) != null) return false;
        String id = UUID.randomUUID().toString();
        String sql = "INSERT INTO teams(id,name,leader,date,home,pvp,members,membersEditHome,membersEditTeammates,membersEditVisitHome,membersEditPvp,membersEditChat) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, name);
            ps.setString(3, leader.toString());
            ps.setString(4, String.valueOf(System.currentTimeMillis()));
            ps.setString(5, null);
            ps.setBoolean(6, false);
            ps.setString(7, leader.toString());
            ps.setString(8, ""); ps.setString(9, ""); ps.setString(10, ""); ps.setString(11, ""); ps.setString(12, "");
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().warning("createTeam failed: " + e.getMessage());
            return false;
        }
    }

    public void disband(String teamId) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("DELETE FROM teams WHERE id=?")) {
            ps.setString(1, teamId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
        invites.entrySet().removeIf(e -> teamId.equals(e.getValue()));
    }

    public void setHome(String teamId, Location loc) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("UPDATE teams SET home=? WHERE id=?")) {
            ps.setString(1, LocationUtil.serialize(loc));
            ps.setString(2, teamId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    public Location getHome(TeamData team) {
        if (team == null || team.home == null) return null;
        return LocationUtil.deserialize(team.home);
    }

    public void invite(UUID target, String teamId) { invites.put(target, teamId); }
    public String getInvite(UUID target) { return invites.get(target); }
    public void clearInvite(UUID target) { invites.remove(target); }

    public boolean addMember(String teamId, UUID uuid) {
        TeamData t = getTeamById(teamId);
        if (t == null) return false;
        if (t.members.stream().anyMatch(m -> m.equalsIgnoreCase(uuid.toString()))) return true;
        int limit = plugin.getConfigManager().config().getInt("TEAM.LIMIT-MEMBERS", 10);
        if (t.members.size() >= limit) return false;
        t.members.add(uuid.toString());
        return saveMembers(teamId, t.members);
    }

    public boolean removeMember(String teamId, UUID uuid) {
        TeamData t = getTeamById(teamId);
        if (t == null) return false;
        t.members.removeIf(m -> m.equalsIgnoreCase(uuid.toString()));
        return saveMembers(teamId, t.members);
    }

    private boolean saveMembers(String teamId, List<String> members) {
        String joined = String.join(",", members);
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("UPDATE teams SET members=? WHERE id=?")) {
            ps.setString(1, joined);
            ps.setString(2, teamId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) { return false; }
    }
}
