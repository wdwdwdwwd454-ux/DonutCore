package com.donutcore;

import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.LocationUtil;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AfkToolCommand implements CommandExecutor, Listener {
    private final DonutCore plugin;
    private final Map<UUID, Location[]> selections = new ConcurrentHashMap<>();
    private BukkitTask task;
    private int secondsLeft = 0;

    public AfkToolCommand(DonutCore plugin) {
        this.plugin = plugin;
        startTask();
    }

    private void startTask() {
        if (task != null) task.cancel();
        int everyMin = Math.max(1, plugin.getConfigManager().config().getInt("AFKTOOL.SHARDS-EVERY-MINUTES", 1));
        secondsLeft = everyMin * 60;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            secondsLeft--;
            if (secondsLeft <= 0) {
                secondsLeft = everyMin * 60;
                giveShardsToPlayersInRegion();
            } else {
                broadcastCountdown();
            }
        }, 20L, 20L);
    }

    private boolean isAfkToolActive() {
        var cfg = plugin.getConfigManager().config();
        if (!cfg.getBoolean("AFKTOOL.ENABLED", true)) return false;
        Location p1 = LocationUtil.deserialize(cfg.getString("AFKTOOL.REGION-POS1", ""));
        Location p2 = LocationUtil.deserialize(cfg.getString("AFKTOOL.REGION-POS2", ""));
        return p1 != null && p2 != null && p1.getWorld() != null && p2.getWorld() != null;
    }

    private void broadcastCountdown() {
        if (!isAfkToolActive()) return;
        String msg = plugin.getConfigManager().config().getString("AFKTOOL.COUNTDOWN-MESSAGE", "&#A303F9Next AFK shard in &f%seconds%s");
        boolean actionbar = plugin.getConfigManager().config().getBoolean("AFKTOOL.COUNTDOWN-ACTIONBAR", true);
        String rendered = TextUtil.apply(msg, Map.of("seconds", String.valueOf(secondsLeft), "timer", String.valueOf(secondsLeft)));
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (actionbar) p.sendActionBar(TextUtil.color(rendered));
            else p.sendMessage(TextUtil.color(rendered));
        }
    }

    private void giveShardsToPlayersInRegion() {
        if (!isAfkToolActive()) return;
        int amount = Math.max(0, plugin.getConfigManager().config().getInt("AFKTOOL.SHARDS-AMOUNT", 1));
        if (amount <= 0) return;
        var cfg = plugin.getConfigManager().config();
        Location p1 = LocationUtil.deserialize(cfg.getString("AFKTOOL.REGION-POS1", ""));
        Location p2 = LocationUtil.deserialize(cfg.getString("AFKTOOL.REGION-POS2", ""));
        if (p1 == null || p2 == null) return;
        int minX = Math.min(p1.getBlockX(), p2.getBlockX());
        int maxX = Math.max(p1.getBlockX(), p2.getBlockX());
        int minY = Math.min(p1.getBlockY(), p2.getBlockY());
        int maxY = Math.max(p1.getBlockY(), p2.getBlockY());
        int minZ = Math.min(p1.getBlockZ(), p2.getBlockZ());
        int maxZ = Math.max(p1.getBlockZ(), p2.getBlockZ());
        String rewardMsg = plugin.getConfigManager().config().getString("AFKTOOL.REWARD-MESSAGE", "&#A303F9+%amount% Shard");
        for (Player p : Bukkit.getOnlinePlayers()) {
            Location l = p.getLocation();
            if (l.getWorld() == null || !l.getWorld().getName().equals(p1.getWorld().getName())) continue;
            if (l.getBlockX() >= minX && l.getBlockX() <= maxX
                    && l.getBlockY() >= minY && l.getBlockY() <= maxY
                    && l.getBlockZ() >= minZ && l.getBlockZ() <= maxZ) {
                int give = amount;
                try (var ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                        "UPDATE profiles SET shards=COALESCE(shards,0)+? WHERE uuid=?")) {
                    ps.setInt(1, give);
                    ps.setString(2, p.getUniqueId().toString());
                    ps.executeUpdate();
                } catch (Exception ignored) {}
                p.sendMessage(TextUtil.apply(rewardMsg, Map.of("amount", String.valueOf(give), "shards", String.valueOf(give))));
            }
        }
    }

    public void stopTask() {
        if (task != null) task.cancel();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!player.hasPermission("economy.afktool")) {
            player.sendMessage(TextUtil.color("&cNo permission."));
            return true;
        }
        ItemStack axe = new ItemStack(Material.WOODEN_AXE);
        ItemMeta meta = axe.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(TextUtil.color("&c&lAFK TOOL"));
            meta.setLore(java.util.List.of(
                    TextUtil.color("&7Right-click two blocks to select the AFK region."),
                    TextUtil.color("&7First click sets position 1, second click sets position 2.")
            ));
            axe.setItemMeta(meta);
        }
        player.getInventory().addItem(axe);
        player.sendMessage(TextUtil.color("&#6BF18DAFK Tool given. Right-click two blocks to set the region."));
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.WOODEN_AXE) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) return;
        String name = TextUtil.color(meta.getDisplayName());
        if (!name.equals("&c&lAFK TOOL")) return;
        event.setCancelled(true);
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Location clicked = event.getClickedBlock().getLocation();
        Location[] sel = selections.computeIfAbsent(player.getUniqueId(), k -> new Location[2]);
        if (sel[0] == null) {
            sel[0] = clicked;
            player.sendMessage(TextUtil.color("&#6BF18DPosition 1 set: X:" + clicked.getBlockX() + " Y:" + clicked.getBlockY() + " Z:" + clicked.getBlockZ()));
            SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
        } else {
            sel[1] = clicked;
            player.sendMessage(TextUtil.color("&#6BF18DPosition 2 set: X:" + clicked.getBlockX() + " Y:" + clicked.getBlockY() + " Z:" + clicked.getBlockZ()));
            SoundUtil.play(plugin, player, "MENUS.BUTTON-CLICK");
            var cfg = plugin.getConfigManager().config();
            cfg.set("AFKTOOL.REGION-POS1", LocationUtil.serialize(sel[0]));
            cfg.set("AFKTOOL.REGION-POS2", LocationUtil.serialize(sel[1]));
            try { cfg.save(new java.io.File(plugin.getDataFolder(), "config.yml")); } catch (Exception ignored) {}
            selections.remove(player.getUniqueId());
            player.sendMessage(TextUtil.color("&aAFK region saved."));
        }
    }
}
