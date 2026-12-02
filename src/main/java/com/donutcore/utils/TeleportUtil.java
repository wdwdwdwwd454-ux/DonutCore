package com.donutcore.utils;

import com.donutcore.DonutCore;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TeleportUtil implements Listener {
    public static final class Pending {
        public final Location start;
        public final Location target;
        public final BukkitTask task;
        public Pending(Location start, Location target, BukkitTask task) { this.start = start; this.target = target; this.task = task; }
    }

    private final DonutCore plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public TeleportUtil(DonutCore plugin) { this.plugin = plugin; }

    public void teleport(Player player, Location target, String cooldownKey) {
        if (player == null || target == null || target.getWorld() == null) return;
        int seconds = 5;
        if (cooldownKey != null) {
            int configured = plugin.getConfigManager().config().getInt("TELEPORT-COOLDOWN." + cooldownKey.toUpperCase(), 5);
            seconds = Math.max(5, configured);
        }
        cancel(player.getUniqueId(), false);
        final int[] left = {seconds};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline()) { cancel(player.getUniqueId(), false); return; }
            if (left[0] <= 0) {
                Pending removed = pending.remove(player.getUniqueId());
                if (removed != null) removed.task.cancel();
                player.teleport(target);
                player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully")));
                SoundUtil.play(plugin, player, "TELEPORT.SUCCESS");
                return;
            }
            String cdMsg = plugin.msg("TELEPORT.COUNTDOWN", "&7 teleporting in #37BFF9%timer%");
            Map<String, String> ph = Map.of("seconds", String.valueOf(left[0]), "timer", String.valueOf(left[0]));
            if (plugin.getConfigManager().config().getBoolean("SETTINGS.TELEPORT-COUNTDOWN-MESSAGE", true)) {
                player.sendMessage(TextUtil.apply(cdMsg, ph));
            }
            if (plugin.getConfigManager().config().getBoolean("SETTINGS.TELEPORT-COUNTDOWN-ACTIONBAR", true)) {
                player.sendActionBar(TextUtil.apply(cdMsg, ph));
            }
            SoundUtil.play(plugin, player, "TELEPORT.COUNTDOWN");
            left[0]--;
        }, 0L, 20L);
        pending.put(player.getUniqueId(), new Pending(player.getLocation().clone(), target, task));
    }

    public void cancel(UUID uuid, boolean notify) {
        Pending p = pending.remove(uuid);
        if (p != null) {
            try { p.task.cancel(); } catch (Exception ignored) {}
            if (notify) {
                Player pl = Bukkit.getPlayer(uuid);
                if (pl != null) {
                    pl.sendMessage(TextUtil.color(plugin.msg("TELEPORT.CANCELED", "&cTeleport canceled because you moved.")));
                    SoundUtil.play(plugin, pl, "TELEPORT.CANCELLED");
                }
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) return;
        Pending p = pending.get(event.getPlayer().getUniqueId());
        if (p != null) cancel(event.getPlayer().getUniqueId(), true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) { cancel(event.getPlayer().getUniqueId(), false); }
}
