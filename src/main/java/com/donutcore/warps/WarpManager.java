package com.donutcore.warps;

import com.donutcore.DonutCore;
import com.donutcore.utils.LocationUtil;
import org.bukkit.Location;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class WarpManager {
    private final DonutCore plugin;

    public WarpManager(DonutCore plugin) { this.plugin = plugin; }

    public Location getWarp(String name) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT location FROM warps WHERE lower(name)=lower(?)")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return LocationUtil.deserialize(rs.getString(1));
            }
        } catch (SQLException ignored) {}
        return null;
    }

    public void setWarp(String name, Location location) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT INTO warps(name,location) VALUES(?,?) ON CONFLICT(name) DO UPDATE SET location=excluded.location")) {
            ps.setString(1, name);
            ps.setString(2, LocationUtil.serialize(location));
            ps.executeUpdate();
        } catch (SQLException e) {
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("REPLACE INTO warps(name,location) VALUES(?,?)")) {
                ps.setString(1, name); ps.setString(2, LocationUtil.serialize(location)); ps.executeUpdate();
            } catch (SQLException ignored) {}
        }
    }

    public boolean deleteWarp(String name) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("DELETE FROM warps WHERE lower(name)=lower(?)")) {
            ps.setString(1, name);
            return ps.executeUpdate() > 0;
        } catch (SQLException ignored) { return false; }
    }

    public List<String> listWarps() {
        List<String> out = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT name FROM warps ORDER BY name COLLATE NOCASE");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(rs.getString(1));
        } catch (SQLException ignored) {}
        return out;
    }
}
