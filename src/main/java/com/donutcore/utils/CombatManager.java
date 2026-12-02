package com.donutcore.utils;

import com.donutcore.DonutCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatManager implements Listener {
    private final DonutCore plugin;
    private final Map<UUID, Long> taggedUntil = new ConcurrentHashMap<>();

    public CombatManager(DonutCore plugin) { this.plugin = plugin; }

    public boolean isTagged(Player player) {
        Long until = taggedUntil.get(player.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    public long remainingSeconds(Player player) {
        Long until = taggedUntil.get(player.getUniqueId());
        if (until == null) return 0;
        return Math.max(0, (until - System.currentTimeMillis() + 999) / 1000);
    }

    public void tag(Player player) {
        if (player == null) return;
        if (!plugin.getConfigManager().config().getBoolean("COMBAT-MANAGER.ENABLED", true)) return;
        List<String> excluded = plugin.getConfigManager().config().getStringList("COMBAT-MANAGER.EXCLUDED-WORLDS");
        if (excluded.stream().anyMatch(w -> w.equalsIgnoreCase(player.getWorld().getName()))) return;
        int seconds = plugin.getConfigManager().config().getInt("COMBAT-MANAGER.COOLDOWN", 20);
        taggedUntil.put(player.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player damager = null;
        if (event.getDamager() instanceof Player p) damager = p;
        else if (event.getDamager() instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof Player p) damager = p;
        if (damager == null || damager.getUniqueId().equals(victim.getUniqueId())) return;

        var t1 = plugin.getTeamManager().getTeamByMember(victim.getUniqueId());
        var t2 = plugin.getTeamManager().getTeamByMember(damager.getUniqueId());
        if (t1 != null && t2 != null && t1.id.equals(t2.id) && !t1.pvp) {
            event.setCancelled(true);
            return;
        }
        tag(victim);
        tag(damager);
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!isTagged(player)) return;
        String msg = event.getMessage().toLowerCase();
        for (String blocked : plugin.getConfigManager().config().getStringList("COMBAT-MANAGER.BLOCK-COMMANDS")) {
            if (blocked == null || blocked.isBlank()) continue;
            String b = blocked.toLowerCase();
            if (msg.equals(b) || msg.startsWith(b + " ")) {
                event.setCancelled(true);
                player.sendMessage(TextUtil.color(plugin.getConfigManager().config().getString("COMBAT-MANAGER.BLOCK-MESSAGE", "&cYou can't use this command in your current status.")));
                return;
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) { taggedUntil.remove(event.getEntity().getUniqueId()); }
    @EventHandler
    public void onQuit(PlayerQuitEvent event) { taggedUntil.remove(event.getPlayer().getUniqueId()); }
}
