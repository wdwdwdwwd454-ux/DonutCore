package com.donutcore.scoreboard;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.List;

public final class ScoreboardManager {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private final DonutCore plugin;
    private int taskId = -1;
    private int titleIndex = 0;

    public ScoreboardManager(DonutCore plugin) { this.plugin = plugin; }

    public void start() {
        if (!plugin.getConfigManager().scoreboard().getBoolean("SCOREBOARD.ENABLED", true)) return;
        int ticks = Math.max(10, plugin.getConfigManager().scoreboard().getInt("SCOREBOARD.TITLE-UPDATE-TICKS", 2) * 10);
        taskId = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 20L, ticks).getTaskId();
    }

    public void stop() {
        if (taskId != -1) { Bukkit.getScheduler().cancelTask(taskId); taskId = -1; }
        if (Bukkit.getScoreboardManager() != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                try { p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard()); } catch (Exception ignored) {}
            }
        }
    }

    public void updateAll() {
        if (plugin.getConfigManager().scoreboard().getBoolean("SCOREBOARD.ENABLED", true)) {
            List<String> titles = plugin.getConfigManager().scoreboard().getStringList("SCOREBOARD.TITLE");
            if (!titles.isEmpty()) titleIndex = (titleIndex + 1) % Math.max(1, titles.size());
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            update(p);
            updateTab(p);
        }
    }

    public void update(Player player) {
        if (player == null || !player.isOnline()) return;
        updateTab(player);
        if (!plugin.getConfigManager().scoreboard().getBoolean("SCOREBOARD.ENABLED", true)) return;
        if (!plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".showScoreboard", true)) {
            try { player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard()); } catch (Exception ignored) {}
            return;
        }
        var cfg = plugin.getConfigManager().scoreboard();
        List<String> titles = cfg.getStringList("SCOREBOARD.TITLE");
        String title = titles.isEmpty() ? "&#37BFF9DonutCore" : titles.get(titleIndex % titles.size());
        Component titleComp = LEGACY.deserialize(renderLine(player, title));

        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("donut", Criteria.DUMMY, titleComp);
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        List<String> lines = cfg.getStringList("SCOREBOARD.LINES");
        int score = Math.min(15, lines.size());
        int lineIdx = 0;
        for (String line : lines) {
            if (score <= 0) break;
            String rendered = renderLine(player, line);
            if (rendered == null) continue;
            if (rendered.isEmpty()) rendered = " ";
            String teamName = "sb_" + lineIdx;
            if (board.getTeam(teamName) != null) board.getTeam(teamName).unregister();
            Team team = board.registerNewTeam(teamName);
            team.prefix(LEGACY.deserialize(rendered));
            String entry = invisibleEntry(lineIdx);
            team.addEntry(entry);
            obj.getScore(entry).setScore(score--);
            lineIdx++;
        }
        player.setScoreboard(board);
    }

    private String invisibleEntry(int idx) {

        StringBuilder sb = new StringBuilder();
        int n = idx;
        sb.append('§').append(Integer.toHexString(n % 16));
        if (n >= 16) sb.append('§').append(Integer.toHexString((n / 16) % 16));
        return sb.toString();
    }

    private void updateTab(Player player) {
        var c = plugin.getConfigManager().config();
        if (c == null || !c.getBoolean("TABLIST.ENABLED", false)) return;
        String header = c.getString("TABLIST.HEADER", "");
        String footer = c.getString("TABLIST.FOOTER", "");
        if (header == null) header = "";
        if (footer == null) footer = "";
        header = header.replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%ping%", String.valueOf(getPing(player)));
        footer = footer.replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%ping%", String.valueOf(getPing(player)));
        Component headerComp = LEGACY.deserialize(renderLine(player, header));
        Component footerComp = LEGACY.deserialize(renderLine(player, footer));
        try { player.sendPlayerListHeaderAndFooter(headerComp, footerComp); } catch (Throwable ignored) {}
    }

    private int getPing(Player p) { try { return p.getPing(); } catch (Throwable t) { return 0; } }

    private String renderLine(Player player, String line) {
        if (line == null) return "";
        String l = line;
        if (l.contains("{team}")) {
            String tpl = plugin.getConfigManager().scoreboard().getString("SCOREBOARD.TEAM", " &#37BFF9🪓 &fTeam &#37BFF9%donut_team%");
            l = l.replace("{team}", tpl);
        }
        if (plugin.getPlaceholderService() != null) return plugin.getPlaceholderService().apply(player, l);
        return TextUtil.color(l);
    }
}