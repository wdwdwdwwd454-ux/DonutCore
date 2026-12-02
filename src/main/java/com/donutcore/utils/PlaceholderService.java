package com.donutcore.utils;

import com.donutcore.DonutCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlaceholderService {
    public static final class ProfileSnapshot {
        public String username = "";
        public double money, moneySpent, moneyMade;
        public int shards, kills, deaths, playtime, killStreak, highestKillStreak, blocksPlaced, blocksBroken, mobsKilled;
        public long updatedAt;
    }

    private final DonutCore plugin;
    private final Map<UUID, ProfileSnapshot> cache = new ConcurrentHashMap<>();
    private volatile long keyallNextAt = 0L;
    private final Map<UUID, Long> rtpCooldownUntil = new ConcurrentHashMap<>();

    public PlaceholderService(DonutCore plugin) { this.plugin = plugin; }

    public void setKeyallNextAt(long ts) { this.keyallNextAt = ts; }
    public long getKeyallNextAt() { return keyallNextAt; }

    public void setRtpCooldown(UUID uuid, long until) { rtpCooldownUntil.put(uuid, until); }
    public long getRtpCooldownRemaining(UUID uuid) {
        Long until = rtpCooldownUntil.get(uuid);
        if (until == null) return 0;
        long rem = (until - System.currentTimeMillis() + 999) / 1000;
        if (rem <= 0) { rtpCooldownUntil.remove(uuid); return 0; }
        return rem;
    }

    public ProfileSnapshot get(Player player) {
        ProfileSnapshot snap = cache.computeIfAbsent(player.getUniqueId(), k -> new ProfileSnapshot());
        long now = System.currentTimeMillis();
        if (now - snap.updatedAt > 3000) {
            refreshAsync(player.getUniqueId(), player.getName());
        }
        if (snap.username == null || snap.username.isBlank()) snap.username = player.getName();
        return snap;
    }

    public void refreshAsync(UUID uuid, String username) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            ProfileSnapshot snap = fetch(uuid, username);
            snap.updatedAt = System.currentTimeMillis();
            cache.put(uuid, snap);
        });
    }

    public ProfileSnapshot fetch(UUID uuid, String username) {
        ProfileSnapshot s = new ProfileSnapshot();
        s.username = username == null ? "" : username;
        String sql = "SELECT * FROM profiles WHERE uuid=? LIMIT 1";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    s.username = safe(rs.getString("username"), s.username);
                    s.money = rs.getDouble("money");
                    s.shards = rs.getInt("shards");
                    s.kills = rs.getInt("kills");
                    s.deaths = rs.getInt("deaths");
                    s.playtime = rs.getInt("playtime");
                    s.killStreak = rs.getInt("killStreak");
                    s.highestKillStreak = rs.getInt("highestKillStreak");
                    s.blocksPlaced = rs.getInt("blocksPlaced");
                    s.blocksBroken = rs.getInt("blocksBroken");
                    s.mobsKilled = rs.getInt("mobsKilled");
                    s.moneySpent = rs.getDouble("moneySpent");
                    s.moneyMade = rs.getDouble("moneyMade");
                }
            }
        } catch (Exception ignored) {}
        return s;
    }

    public void invalidate(UUID uuid) { cache.remove(uuid); }

    public String apply(Player player, String text) {
        if (text == null || text.isEmpty()) return "";
        if (text.indexOf('%') < 0 && text.indexOf('{') < 0) return TextUtil.color(text);
        ProfileSnapshot s = player != null ? get(player) : null;
        String out = text;
        if (player != null && s != null) {
            String teamName = "N/A";
            try { var t = plugin.getTeamManager().getTeamByMember(player.getUniqueId()); if (t != null && t.name != null && !t.name.isBlank()) teamName = t.name; } catch (Exception ignored) {}
            out = replaceAll(out, s, player, teamName);
        }
        return TextUtil.color(out);
    }

    private String replaceAll(String in, ProfileSnapshot s, Player player, String team) {
        String out = in;
        String username = player.getName();
        int ping = getPing(player);
        String keyall = formatDuration(Math.max(0, (keyallNextAt - System.currentTimeMillis() + 999) / 1000));
        String rtp = String.valueOf(getRtpCooldownRemaining(player.getUniqueId()));
        String billford = plugin.getBillfordManager() != null ? plugin.getBillfordManager().getCountdown() : "0s";

        out = rep(out, "%donut_username%", username);
        out = rep(out, "%donut_shards%", String.valueOf(s.shards));
        out = rep(out, "%donut_money%", plugin.getEconomyManager().format(s.money));
        out = rep(out, "%donut_nicestShards%", TextUtil.formatCompact(s.shards));
        out = rep(out, "%donut_nicestMoney%", TextUtil.formatCompact(s.money));
        out = rep(out, "%donut_kills%", String.valueOf(s.kills));
        out = rep(out, "%donut_deaths%", String.valueOf(s.deaths));
        out = rep(out, "%donut_playtime%", formatPlaytime(s.playtime));
        out = rep(out, "%donut_killStreak%", String.valueOf(s.killStreak));
        out = rep(out, "%donut_highestKillStreak%", String.valueOf(s.highestKillStreak));
        out = rep(out, "%donut_blocksPlaced%", String.valueOf(s.blocksPlaced));
        out = rep(out, "%donut_blocksBroken%", String.valueOf(s.blocksBroken));
        out = rep(out, "%donut_mobsKilled%", String.valueOf(s.mobsKilled));
        out = rep(out, "%donut_moneySpent%", plugin.getEconomyManager().format(s.moneySpent));
        out = rep(out, "%donut_moneyMade%", plugin.getEconomyManager().format(s.moneyMade));
        out = rep(out, "%donut_ping%", String.valueOf(ping));
        out = rep(out, "%donut_team%", team);
        out = rep(out, "%donut_keyall_countdown%", keyall);
        out = rep(out, "%donut_rtp_countdown%", rtp);
        out = rep(out, "%donut_billford_countdown%", billford);

        out = rep(out, "%economy_username%", username);
        out = rep(out, "%economy_shards%", String.valueOf(s.shards));
        out = rep(out, "%economy_money%", plugin.getEconomyManager().format(s.money));
        out = rep(out, "%economy_nicestShards%", TextUtil.formatCompact(s.shards));
        out = rep(out, "%economy_nicestMoney%", TextUtil.formatCompact(s.money));
        out = rep(out, "%economy_kills%", String.valueOf(s.kills));
        out = rep(out, "%economy_deaths%", String.valueOf(s.deaths));
        out = rep(out, "%economy_playtime%", formatPlaytime(s.playtime));
        out = rep(out, "%economy_killStreak%", String.valueOf(s.killStreak));
        out = rep(out, "%economy_highestKillStreak%", String.valueOf(s.highestKillStreak));
        out = rep(out, "%economy_blocksPlaced%", String.valueOf(s.blocksPlaced));
        out = rep(out, "%economy_blocksBroken%", String.valueOf(s.blocksBroken));
        out = rep(out, "%economy_mobsKilled%", String.valueOf(s.mobsKilled));
        out = rep(out, "%economy_moneySpent%", plugin.getEconomyManager().format(s.moneySpent));
        out = rep(out, "%economy_moneyMade%", plugin.getEconomyManager().format(s.moneyMade));
        out = rep(out, "%economy_ping%", String.valueOf(ping));
        out = rep(out, "%economy_team%", team);
        out = rep(out, "%economy_keyall_countdown%", keyall);
        out = rep(out, "%economy_rtp_countdown%", rtp);
        out = rep(out, "%economy_billford_countdown%", billford);
        return out;
    }

    private String rep(String s, String k, String v) { return s.contains(k) ? s.replace(k, v == null ? "" : v) : s; }
    private String safe(String v, String def) { return v == null ? def : v; }

    private int getPing(Player p) { try { return p.getPing(); } catch (Throwable t) { return 0; } }

    public String formatPlaytime(int minutes) {
        int h = minutes / 60; int m = minutes % 60;
        if (h > 0) return h + "h " + m + "m";
        return m + "m";
    }

    public String formatDuration(long seconds) {
        if (seconds <= 0) return "0s";
        long h = seconds / 3600; long m = (seconds % 3600) / 60; long s = seconds % 60;
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }
}
