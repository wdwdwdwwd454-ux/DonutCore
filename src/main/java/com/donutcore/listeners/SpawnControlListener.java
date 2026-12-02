package com.donutcore.listeners;

import com.donutcore.DonutCore;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

public final class SpawnControlListener implements Listener {
    private final DonutCore plugin;
    public SpawnControlListener(DonutCore plugin) { this.plugin = plugin; }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) return;
        if (event.getEntityType() == EntityType.PHANTOM) {
            int radius = plugin.getConfigManager().config().getInt("SETTINGS.PHANTOM-SPAWN-RADIUS", 40);
            for (Player p : event.getLocation().getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(event.getLocation()) <= (double) radius * radius) {
                    if (plugin.getConfigManager().playerSettings().getBoolean(p.getUniqueId() + ".DISABLE_PHANTOM_SPAWN", false)) {
                        event.setCancelled(true);
                        return;
                    }
                }
            }
        }
        int mobRadius = plugin.getConfigManager().config().getInt("SETTINGS.MOB-SPAWN-RADIUS", 50);
        for (Player p : event.getLocation().getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(event.getLocation()) <= (double) mobRadius * mobRadius) {
                if (plugin.getConfigManager().playerSettings().getBoolean(p.getUniqueId() + ".DISABLE_MOB_SPAWN", false)) {
                    if (event.getEntity() instanceof org.bukkit.entity.Monster) {
                        event.setCancelled(true);
                        return;
                    }
                }
            }
        }
    }
}
