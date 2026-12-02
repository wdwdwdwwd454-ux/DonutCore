package com.donutcore.homes;

import com.donutcore.DonutCore;
import com.donutcore.utils.LocationUtil;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.UUID;

public final class HomesManager {
    private final DonutCore plugin;

    public HomesManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public int getMaxHomes(Player player) {
        if (player == null) return 1;
        int base = Math.max(1, plugin.getConfigManager().config().getInt("SETTINGS.HOME-DEFAULT", 3));

        int max = base;
        if (player.hasPermission("economy.home.slot.default")) max = Math.max(max, base);
        for (int i = 2; i <= 10; i++) {
            if (player.hasPermission("economy.home.slot." + i)) max = Math.max(max, i);
        }

        for (int i = 10; i >= 1; i--) {
            if (player.hasPermission("donutcore.homes." + i)) max = Math.max(max, i);
        }
        return Math.min(Math.max(max, 1), 10);
    }

    public Location getHome(UUID uuid, int slot) {
        if (slot < 1 || slot > 10) return null;
        String col = "home" + slot;
        String sql = "SELECT " + col + " FROM profiles WHERE uuid=?";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return LocationUtil.deserialize(rs.getString(1));
            }
        } catch (SQLException ignored) {
        }
        return null;
    }

    public void setHome(UUID uuid, int slot, Location location) {
        if (slot < 1 || slot > 10) return;
        String col = "home" + slot;
        String sql = "UPDATE profiles SET " + col + "=? WHERE uuid=?";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, LocationUtil.serialize(location));
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("Failed to set home: " + e.getMessage());
        }
    }

    public void deleteHome(UUID uuid, int slot) {
        if (slot < 1 || slot > 10) return;
        String col = "home" + slot;
        String sql = "UPDATE profiles SET " + col + "=NULL WHERE uuid=?";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("Failed to delete home: " + e.getMessage());
        }
    }

    public int parseSlot(String arg) {
        if (arg == null) return -1;
        String s = arg.toLowerCase(Locale.ROOT).replace("home-", "").replace("home", "").trim();
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
