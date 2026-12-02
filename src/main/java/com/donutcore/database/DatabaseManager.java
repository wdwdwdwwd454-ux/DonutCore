package com.donutcore.database;

import com.donutcore.DonutCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.File;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class DatabaseManager {
    private final DonutCore plugin;
    private Connection connection;

    public DatabaseManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public synchronized boolean connect() {
        try {
            if (connection != null && !connection.isClosed()) return true;
            Class.forName("org.sqlite.JDBC");
            File dbFile = resolveDbFile();
            File parent = dbFile.getParentFile();
            if (parent != null) parent.mkdirs();
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
                st.execute("PRAGMA foreign_keys=ON");
            }
            ensureSchema();
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to open SQLite database", e);
            return false;
        }
    }

    private File resolveDbFile() {
        String configured = "plugins/DonutCore/data/economy.db";
        try {
            if (plugin.getConfigManager() != null && plugin.getConfigManager().database() != null) {
                configured = plugin.getConfigManager().database().getString("SQLITE.FILE", configured);
            }
        } catch (Exception ignored) {
        }
        if (configured == null || configured.isBlank()) configured = "plugins/DonutCore/data/economy.db";
        File f = new File(configured);
        if (!f.isAbsolute()) {

            f = new File(new File("."), configured);
        }

        if (!f.exists()) {
            File dataDefault = new File(plugin.getDataFolder(), "data/economy.db");
            if (dataDefault.exists()) return dataDefault;
        }
        return f;
    }

    public synchronized Connection getConnection() {
        return connection;
    }

    public synchronized void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            plugin.getLogger().warning("Error closing database: " + e.getMessage());
        }
    }

    private void ensureSchema() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS profiles (uuid TEXT PRIMARY KEY, username TEXT, shards INT DEFAULT 0, money DOUBLE DEFAULT 0, playtime INT DEFAULT 0, kills INT DEFAULT 0, deaths INT DEFAULT 0, killStreak INT DEFAULT 0, highestKillStreak INT DEFAULT 0, blocksPlaced INT DEFAULT 0, blocksBroken INT DEFAULT 0, mobsKilled INT DEFAULT 0, moneySpent DOUBLE DEFAULT 0, moneyMade DOUBLE DEFAULT 0)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS sell_history (uuid TEXT, material TEXT, amount INT DEFAULT 0, price DOUBLE DEFAULT 0, PRIMARY KEY(uuid, material))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS sell_multipliers (uuid TEXT, category TEXT, earned DOUBLE DEFAULT 0, PRIMARY KEY(uuid, category))");

        }
    }

    public void runAsync(Runnable task) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                task.run();
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Database async task failed", e);
            }
        });
    }

    public <T> void supplyAsync(java.util.concurrent.Callable<T> supplier, Consumer<T> syncCallback) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            T result = null;
            try {
                result = supplier.call();
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Database async query failed", e);
            }
            T finalResult = result;
            Bukkit.getScheduler().runTask(plugin, () -> syncCallback.accept(finalResult));
        });
    }

    public synchronized void ensureProfile(UUID uuid, String username) {
        String sql = "INSERT OR IGNORE INTO profiles(uuid, username) VALUES(?,?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, username);
            ps.executeUpdate();
            try (PreparedStatement up = connection.prepareStatement("UPDATE profiles SET username=? WHERE uuid=?")) {
                up.setString(1, username);
                up.setString(2, uuid.toString());
                up.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("ensureProfile failed: " + e.getMessage());
        }
    }

    public synchronized double getMoney(UUID uuid) {
        try (PreparedStatement ps = connection.prepareStatement("SELECT money FROM profiles WHERE uuid=?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble("money");
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getMoney failed: " + e.getMessage());
        }
        return 0D;
    }

    public synchronized void setMoney(UUID uuid, double amount) {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE profiles SET money=? WHERE uuid=?")) {
            ps.setDouble(1, amount);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("setMoney failed: " + e.getMessage());
        }
    }

    public synchronized void addMoney(UUID uuid, double delta) {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE profiles SET money = COALESCE(money,0) + ? WHERE uuid=?")) {
            ps.setDouble(1, delta);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("addMoney failed: " + e.getMessage());
        }
    }

    public synchronized boolean transferMoney(UUID from, UUID to, double amount) {
        boolean old = true;
        try {
            old = connection.getAutoCommit();
            connection.setAutoCommit(false);
            double bal = getMoney(from);
            if (bal < amount) {
                connection.rollback();
                connection.setAutoCommit(old);
                return false;
            }
            try (PreparedStatement a = connection.prepareStatement("UPDATE profiles SET money = COALESCE(money,0) - ? WHERE uuid=?");
                 PreparedStatement b = connection.prepareStatement("UPDATE profiles SET money = COALESCE(money,0) + ? WHERE uuid=?")) {
                a.setDouble(1, amount); a.setString(2, from.toString()); a.executeUpdate();
                b.setDouble(1, amount); b.setString(2, to.toString()); b.executeUpdate();
            }
            connection.commit();
            connection.setAutoCommit(old);
            return true;
        } catch (SQLException e) {
            try { connection.rollback(); connection.setAutoCommit(old); } catch (SQLException ignored) {}
            plugin.getLogger().warning("transferMoney failed: " + e.getMessage());
            return false;
        }
    }

    public synchronized String getProfileString(UUID uuid, String column) {
        String sql = "SELECT " + column + " FROM profiles WHERE uuid=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString(1);
            }
        } catch (SQLException e) {

        }
        return null;
    }

    public synchronized void setProfileString(UUID uuid, String column, String value) {
        String sql = "UPDATE profiles SET " + column + "=? WHERE uuid=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, value);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().fine("setProfileString failed for " + column + ": " + e.getMessage());
        }
    }

    public synchronized int getProfileInt(UUID uuid, String column) {
        String sql = "SELECT " + column + " FROM profiles WHERE uuid=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException ignored) {
        }
        return 0;
    }

    public synchronized void setProfileInt(UUID uuid, String column, int value) {
        String sql = "UPDATE profiles SET " + column + "=? WHERE uuid=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, value);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public synchronized ResultSet query(String sql) throws SQLException {
        return connection.createStatement().executeQuery(sql);
    }
}
