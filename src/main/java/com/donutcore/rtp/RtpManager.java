package com.donutcore.rtp;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class RtpManager {
    private final DonutCore plugin;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    private final Random random = new Random();

    public RtpManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() { return plugin.getConfigManager().rtp(); }

    public void openMenu(Player player) {
        FileConfiguration m = cfg();
        String title = m.getString("RTP-MENU.TITLE", "&8ʀᴀɴᴅᴏᴍ ᴛᴇʟᴇᴘᴏʀᴛ");
        int size = m.getInt("RTP-MENU.SIZE", 27);
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("rtp");
        var inv = MenuUtil.create(holder, size, title);
        var sec = m.getConfigurationSection("RTP-MENU.BUTTONS");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                String p = "RTP-MENU.BUTTONS." + key;
                int slot = m.getInt(p + ".SLOT", -1);
                if (slot < 0 || slot >= inv.getSize()) continue;
                String worldName = m.getString(p + ".WORLD", "world");
                World w = Bukkit.getWorld(worldName);
                int players = w == null ? 0 : w.getPlayers().size();
                int ping = 0;
                try { ping = player.getPing(); } catch (Throwable ignored) {}
                Map<String, String> ph = new HashMap<>();
                ph.put("players", String.valueOf(players));
                ph.put("ping", String.valueOf(ping));
                ph.put("world", worldName);
                var item = ItemUtil.build(
                        m.getString(p + ".MATERIAL", "GRASS_BLOCK"),
                        m.getString(p + ".DISPLAY-NAME", key),
                        m.getStringList(p + ".LORE"), ph);
                inv.setItem(slot, item);
                holder.actions().put(slot, "RTP:" + key);
            }
        }
        player.openInventory(inv);
    }

    public void teleportFromMenu(Player player, String buttonKey) {
        FileConfiguration c = cfg();
        String base = "RTP-MENU.BUTTONS." + buttonKey;
        if (!c.getBoolean(base + ".ENABLED", true)) {
            player.sendMessage(TextUtil.color(c.getString("MESSAGES.DESTINATION-DISABLED", "&cThis RTP destination is currently disabled.")));
            return;
        }
        String worldName = c.getString(base + ".WORLD", "world");
        teleport(player, worldName);
    }

    public long getRemainingCooldown(Player player, String worldName) {
        long now = System.currentTimeMillis();
        long last = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        int cooldownSec = getEffectiveCooldown(player, worldName);
        long rem = (last + cooldownSec * 1000L - now) / 1000L;
        return Math.max(0, rem);
    }

    private int getEffectiveCooldown(Player player, String worldName) {
        FileConfiguration c = cfg();
        int base = c.getInt("WORLD-SETTINGS." + worldName + ".COOLDOWN", c.getInt("TELEPORT-COOLDOWN.RTP", 30));

        int best = base;
        if (player != null) {
            for (int i = 0; i <= 3600; i++) {

            }
        }

        try {
            if (player != null) {
                for (var info : player.getEffectivePermissions()) {
                    if (!info.getValue()) continue;
                    String perm = info.getPermission().toLowerCase(Locale.ROOT);
                    String prefix = "economy.rtp.cooldown." + worldName.toLowerCase(Locale.ROOT) + ".";
                    if (perm.startsWith(prefix)) {
                        String num = perm.substring(prefix.length());
                        try {
                            int n = Integer.parseInt(num);
                            if (n >= 0 && n < best) best = n;
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
        } catch (Throwable ignored) {}
        return Math.max(0, best);
    }

    public void teleport(Player player, String worldName) {
        FileConfiguration c = cfg();
        if (!c.getBoolean("ENABLED", true)) {
            player.sendMessage(TextUtil.color(c.getString("MESSAGES.DISABLED", "&cRTP is currently disabled.")));
            return;
        }
        if (c.getStringList("DENIED-WORLDS").stream().anyMatch(w -> w.equalsIgnoreCase(worldName))) {
            player.sendMessage(TextUtil.color(c.getString("MESSAGES.WORLD-NOT-EXIST", "&cThe world does not exist.")));
            return;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            player.sendMessage(TextUtil.color(c.getString("MESSAGES.WORLD-NOT-EXIST", "&cThe world does not exist.")));
            return;
        }
        int maxPlayers = c.getInt("SETTINGS.PLAYERS-IN-RTP", 3);
        if (active.size() >= maxPlayers && !active.contains(player.getUniqueId())) {
            player.sendMessage(TextUtil.color(c.getString("MESSAGES.MAX-PLAYERS", "&cToo many players are using RTP right now. Please try again later.")));
            return;
        }
        long remaining = getRemainingCooldown(player, worldName);
        if (remaining > 0) {
            player.sendMessage(TextUtil.color(c.getString("MESSAGES.COOLDOWN", "&cYou can't rtp for another {remaining}s.").replace("{remaining}", String.valueOf(remaining))));
            return;
        }
        active.add(player.getUniqueId());
        player.sendMessage(TextUtil.color(c.getString("MESSAGES.SEARCHING", "&#6BF18DSearching for a safe location in {world}...").replace("{world}", worldName)));
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Location safe = findSafe(worldName, world);
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    if (!player.isOnline()) return;
                    if (safe == null) {
                        int attempts = c.getInt("SETTINGS.MAX-ATTEMPTS", 16);
                        player.sendMessage(TextUtil.color(c.getString("MESSAGES.MAX-ATTEMPTS", "&cCould not find a safe location after %attempts% attempts.").replace("%attempts%", String.valueOf(attempts))));
                        return;
                    }
                    if (plugin.getTeleportUtil() != null) {
                        plugin.getTeleportUtil().teleport(player, safe, "RTP");
                    } else {
                        player.teleport(safe);
                    }
                    long until = System.currentTimeMillis() + getEffectiveCooldown(player, worldName) * 1000L;
                    cooldowns.put(player.getUniqueId(), System.currentTimeMillis());
                    if (plugin.getPlaceholderService() != null) plugin.getPlaceholderService().setRtpCooldown(player.getUniqueId(), until);
                    player.sendMessage(TextUtil.color(c.getString("MESSAGES.SAFE-LOCATION-FOUND", "&#6BF18DSafe location found at: X:{x} Y:{y} Z:{z}")
                            .replace("{x}", String.valueOf(safe.getBlockX()))
                            .replace("{y}", String.valueOf(safe.getBlockY()))
                            .replace("{z}", String.valueOf(safe.getBlockZ()))));
                } finally {
                    active.remove(player.getUniqueId());
                }
            });
        });
    }

    private Location findSafe(String worldName, World world) {
        FileConfiguration c = cfg();
        int attempts = c.getInt("SETTINGS.MAX-ATTEMPTS", 16);
        int min = c.getInt("WORLD-SETTINGS." + worldName + ".MIN-RADIUS", 500);
        int max = c.getInt("WORLD-SETTINGS." + worldName + ".MAX-RADIUS", 2000);
        int cx = c.getInt("WORLD-SETTINGS." + worldName + ".CENTER-X", 0);
        int cz = c.getInt("WORLD-SETTINGS." + worldName + ".CENTER-Z", 0);
        for (int i = 0; i < attempts; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int radius = min + random.nextInt(Math.max(1, max - min + 1));
            int x = cx + (int) Math.round(Math.cos(angle) * radius);
            int z = cz + (int) Math.round(Math.sin(angle) * radius);
            Location loc = findAt(world, x, z);
            if (loc != null) return loc;
        }
        return null;
    }

    private Location findAt(World world, int x, int z) {
        int y;
        if (world.getEnvironment() == World.Environment.NETHER) {
            y = findNetherY(world, x, z);
            if (y < 0) return null;
        } else {
            y = world.getHighestBlockYAt(x, z);
        }
        Block ground = world.getBlockAt(x, y, z);
        Block feet = world.getBlockAt(x, y + 1, z);
        Block head = world.getBlockAt(x, y + 2, z);
        if (ground.isLiquid() || !ground.getType().isSolid()) return null;
        Material g = ground.getType();
        if (g == Material.LAVA || g == Material.FIRE || g == Material.MAGMA_BLOCK || g == Material.CACTUS) return null;
        if (feet.getType().isSolid() || head.getType().isSolid()) return null;
        return new Location(world, x + 0.5, y + 1, z + 0.5);
    }

    private int findNetherY(World world, int x, int z) {
        for (int y = 100; y > 30; y--) {
            Block b = world.getBlockAt(x, y, z);
            Block a = world.getBlockAt(x, y + 1, z);
            Block a2 = world.getBlockAt(x, y + 2, z);
            if (b.getType().isSolid() && !b.isLiquid() && b.getType() != Material.BEDROCK
                    && !a.getType().isSolid() && !a.isLiquid() && !a2.getType().isSolid() && !a2.isLiquid()) {
                return y;
            }
        }
        return -1;
    }
}
