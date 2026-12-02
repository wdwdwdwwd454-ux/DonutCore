package com.donutcore.listeners;

import com.donutcore.DonutCore;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CoreListener implements Listener {
    private final DonutCore plugin;
    private final java.util.Map<UUID, Long> killShardCooldown = new ConcurrentHashMap<>();
    public CoreListener(DonutCore plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getEconomyManager().ensureProfile(player);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) plugin.getScoreboardManager().update(player);
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getConfigManager().savePlayerSettings();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        inc(event.getPlayer().getUniqueId().toString(), "blocksPlaced", 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.LivingEntity)) return;
        if (event.getEntity() instanceof Player) return;
        for (Player p : event.getLocation().getWorld().getPlayers()) {
            if (!plugin.getConfigManager().playerSettings().getBoolean(p.getUniqueId() + ".DISABLE_MOB_SPAWN", false)) continue;
            if (p.getLocation().distanceSquared(event.getLocation()) <= 48 * 48) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {

    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTotemPop(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".TOTEM_PARTICLES", true)) return;
        try {
            player.getWorld().spawnParticle(org.bukkit.Particle.TOTEM_OF_UNDYING,
                    player.getLocation().add(0, 1, 0), 60, 1.0, 1.0, 1.0, 0.1);
        } catch (Throwable ignored) {}
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        inc(event.getPlayer().getUniqueId().toString(), "blocksBroken", 1);
        if (isAmethystTool(event.getPlayer().getInventory().getItemInMainHand())) {
            SoundUtil.play(plugin, event.getPlayer(), "DRILL.AMETHYST-BREAK");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer != null && !(event.getEntity() instanceof Player)) {
            inc(killer.getUniqueId().toString(), "mobsKilled", 1);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        exec("UPDATE profiles SET deaths=COALESCE(deaths,0)+1, killStreak=0 WHERE uuid=?", victim.getUniqueId().toString());
        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            exec("UPDATE profiles SET kills=COALESCE(kills,0)+1, killStreak=COALESCE(killStreak,0)+1, highestKillStreak=MAX(COALESCE(highestKillStreak,0), COALESCE(killStreak,0)+1) WHERE uuid=?", killer.getUniqueId().toString());
            plugin.getBountyManager().claim(killer, victim);
            awardKillShards(killer);
        }

        if (plugin.getConfigManager().playerSettings().getBoolean(victim.getUniqueId() + ".DESTROY_PEARL_ON_DEATH", true)) {
            victim.getInventory().remove(Material.ENDER_PEARL);
        }
        FileConfiguration dm = plugin.getConfigManager().deathMessages();
        if (dm != null && dm.getBoolean("MESSAGES.ENABLED", true)) {
            String prefix = dm.getString("MESSAGES.PREFIX", "");
            String msg = dm.getString("MESSAGES.DEFAULT", "{player} died");
            String key = event.getEntity().getLastDamageCause() == null ? "DEFAULT" : event.getEntity().getLastDamageCause().getCause().name().replace('-', '_');
            if (dm.contains("MESSAGES." + key)) {
                if (dm.isConfigurationSection("MESSAGES." + key)) {
                    msg = killer != null ? dm.getString("MESSAGES." + key + ".PVP", dm.getString("MESSAGES." + key + ".NORMAL", msg))
                            : dm.getString("MESSAGES." + key + ".NORMAL", msg);
                } else {
                    msg = dm.getString("MESSAGES." + key, msg);
                }
            }
            String rendered = TextUtil.apply(prefix + msg, Map.of(
                    "player", victim.getName(),
                    "killer", killer == null ? "Unknown" : killer.getName()));
            event.setDeathMessage(rendered);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        FileConfiguration cfg = plugin.getConfigManager().config();
        String spawnLoc = cfg.getString("LOCATIONS.SPAWN-LOCATION", "");
        var loc = com.donutcore.utils.LocationUtil.deserialize(spawnLoc);
        if (loc != null && loc.getWorld() != null && !cfg.getBoolean("SETTINGS.RESPAWN-ON-BED", false)) {
            event.setRespawnLocation(loc);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> giveRespawnKit(player), 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemBreak(PlayerItemBreakEvent event) {
        if (isAmethystTool(event.getBrokenItem())) {
            SoundUtil.play(plugin, event.getPlayer(), "DRILL.ITEM-BREAK");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        SoundUtil.play(plugin, event.getPlayer(), "BUCKET.FILL");
    }

    private void giveRespawnKit(Player player) {
        if (player == null || !player.isOnline()) return;
        FileConfiguration cfg = plugin.getConfigManager().config();
        boolean chainmail = cfg.getBoolean("SETTINGS.CHAINMAIL-ON-RESPAWN", true);
        if (!chainmail) return;

        boolean playerSetting = plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".CHAINMAIL_ON_RESPAWN", true);
        if (!playerSetting) return;
        List<?> items = cfg.getList("SETTINGS.CHAINMAIL-RESPAWN-ITEMS");
        if (items == null) return;
        for (Object o : items) {
            if (!(o instanceof java.util.Map<?,?> map)) continue;
            Object matObj = map.get("MATERIAL");
            if (matObj == null) continue;
            Material mat = Material.matchMaterial(String.valueOf(matObj));
            if (mat == null) continue;
            int amount = 1;
            Object amt = map.get("AMOUNT");
            if (amt instanceof Number n) amount = Math.max(1, n.intValue());
            ItemStack is = new ItemStack(mat, amount);
            player.getInventory().addItem(is);
        }
    }

    private void inc(String uuid, String col, int delta) {
        exec("UPDATE profiles SET " + col + "=COALESCE(" + col + ",0)+? WHERE uuid=?", uuid, delta);
    }

    private void exec(String sql, String uuid) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }
    private void exec(String sql, String uuid, int delta) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setString(2, uuid);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    private void awardKillShards(Player killer) {
        var cfg = plugin.getConfigManager().config();
        int amount = Math.max(0, cfg.getInt("SETTINGS.SHARDS-PER-KILL", 10));
        if (amount <= 0) return;
        int cooldownSec = Math.max(0, cfg.getInt("SETTINGS.SHARDS-KILL-COOLDOWN", 120));
        long now = System.currentTimeMillis();
        java.util.UUID id = killer.getUniqueId();
        long until = killShardCooldown.getOrDefault(id, 0L);
        if (cooldownSec > 0 && now < until) return;
        killShardCooldown.put(id, now + cooldownSec * 1000L);
        int give = amount;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "UPDATE profiles SET shards=COALESCE(shards,0)+? WHERE uuid=?")) {
            ps.setInt(1, give);
            ps.setString(2, id.toString());
            ps.executeUpdate();
        } catch (Exception ignored) {}
        String msg = cfg.getString("SETTINGS.SHARDS-KILL-MESSAGE", "&#A303F9+%amount% Shard");
        killer.sendMessage(TextUtil.apply(msg, Map.of("amount", String.valueOf(give), "shards", String.valueOf(give))));
    }


    private boolean isAmethystTool(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return false;
        var meta = it.getItemMeta();
        String name = meta.hasDisplayName() ? meta.getDisplayName() : "";
        java.util.List<String> lore = meta.hasLore() ? meta.getLore() : java.util.Collections.emptyList();
        String plainName = org.bukkit.ChatColor.stripColor(TextUtil.color(name)).toLowerCase(java.util.Locale.ROOT);
        if (plainName.contains("amethyst") || name.contains("ᴀᴍᴇᴛʜʏѕᴛ")) {
            return true;
        }
        for (String l : lore) {
            String s = org.bukkit.ChatColor.stripColor(TextUtil.color(l == null ? "" : l)).toLowerCase(java.util.Locale.ROOT);
            if (s.contains("self destruct") || s.contains("blocks per break") || s.contains("breaks trees") || s.contains("instantly sells") || s.contains("drains 27")) {
                return true;
            }
        }
        return false;
    }

}