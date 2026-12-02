package com.donutcore.commands;

import com.donutcore.DonutCore;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.Map;

public final class ExtraCommand implements CommandExecutor {
    private final DonutCore plugin;
    public ExtraCommand(DonutCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        var cfg = plugin.getConfigManager().config();
        switch (name) {
            case "shards" -> {
                if (!cfg.getBoolean("COMMANDS.SHARDS", true)) { disabled(player); return true; }
                plugin.getEconomyManager().ensureProfile(player);
                int shards = plugin.getDatabaseManager().getProfileInt(player.getUniqueId(), "shards");
                if (args.length >= 1 && sender.hasPermission("economy.admin")) {
                    Player t = Bukkit.getPlayerExact(args[0]);
                    if (t != null) {
                        int ts = plugin.getDatabaseManager().getProfileInt(t.getUniqueId(), "shards");
                        player.sendMessage(TextUtil.apply(plugin.msg("BALANCE.OTHER-SHARDS", "&7{player}'s shards: &#A303F9{amount}"), Map.of("player", t.getName(), "amount", String.valueOf(ts))));
                        return true;
                    }
                }
                player.sendMessage(TextUtil.apply(plugin.msg("BALANCE.YOUR-SHARDS", "&7Your shards: &#A303F9{amount}"), Map.of("amount", String.valueOf(shards))));
                return true;
            }
            case "shardpay" -> {
                if (!cfg.getBoolean("COMMANDS.SHARDPAY", true)) { disabled(player); return true; }
                if (args.length != 2) { player.sendMessage(TextUtil.color("&cUsage: /shardpay <player> <amount>")); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { player.sendMessage(TextUtil.color("&cPlayer not found.")); SoundUtil.play(plugin, player, "COMMANDS.ERROR"); return true; }
                if (target.getUniqueId().equals(player.getUniqueId())) { player.sendMessage(TextUtil.color(plugin.msg("SHARD_PAY.CANT-PAY-SELF", "&cYou cannot pay yourself."))); SoundUtil.play(plugin, player, "COMMANDS.ERROR"); return true; }
                int amount;
                try { amount = parseIntAmount(args[1]); } catch (Exception e) { player.sendMessage(TextUtil.color(plugin.msg("SHARD_PAY.INVALID-AMOUNT", "&cInvalid amount."))); SoundUtil.play(plugin, player, "COMMANDS.ERROR"); return true; }
                if (amount <= 0) { player.sendMessage(TextUtil.color(plugin.msg("SHARD_PAY.MUST-BE-POSITIVE", "&cThe amount must be positive."))); SoundUtil.play(plugin, player, "COMMANDS.ERROR"); return true; }
                plugin.getEconomyManager().ensureProfile(player);
                plugin.getEconomyManager().ensureProfile(target);
                int my = plugin.getDatabaseManager().getProfileInt(player.getUniqueId(), "shards");
                if (my < amount) { player.sendMessage(TextUtil.color(plugin.msg("SHARD_PAY.NOT-ENOUGH-SHARDS", "&cYou don't have enough shards."))); SoundUtil.play(plugin, player, "COMMANDS.ERROR"); return true; }
                plugin.getDatabaseManager().setProfileInt(player.getUniqueId(), "shards", my - amount);
                plugin.getDatabaseManager().setProfileInt(target.getUniqueId(), "shards", plugin.getDatabaseManager().getProfileInt(target.getUniqueId(), "shards") + amount);
                player.sendMessage(TextUtil.apply(plugin.msg("SHARD_PAY.SUCCESS-SENDER", "&7You paid &#37BFF9{player} &#A303F9{amount}&7 shards."), Map.of("player", target.getName(), "amount", String.valueOf(amount))));
                target.sendMessage(TextUtil.apply(plugin.msg("SHARD_PAY.SUCCESS-RECEIVER", "&7You received &#A303F9{amount}&7 shards from &#37BFF9{player}&7."), Map.of("player", player.getName(), "amount", String.valueOf(amount))));
                SoundUtil.play(plugin, player, "PAY.SUCCESS-SENDER");
                SoundUtil.play(plugin, target, "PAY.SUCCESS-RECEIVER");
                return true;
            }
            case "findplayer" -> {
                if (!cfg.getBoolean("COMMANDS.FINDPLAYER", true)) { disabled(player); return true; }
                if (args.length < 1) { player.sendMessage(TextUtil.color("&cUsage: /findplayer <player>")); return true; }
                Player t = Bukkit.getPlayerExact(args[0]);
                if (t == null) { player.sendMessage(TextUtil.color("&cPlayer not found.")); return true; }
                String world = t.getWorld().getName();
                String key = "FINDPLAYER.UNKNOWN";
                if (world.equalsIgnoreCase("world")) key = "FINDPLAYER.OVERWORLD";
                else if (world.equalsIgnoreCase("world_nether")) key = "FINDPLAYER.NETHER";
                else if (world.equalsIgnoreCase("world_the_end")) key = "FINDPLAYER.THE_END";
                String spawn = plugin.getConfigManager().config().getString("LOCATIONS.SPAWN-LOCATION", "");
                String afk = plugin.getConfigManager().config().getString("LOCATIONS.AFK-LOCATION", "");
                var sl = com.donutcore.utils.LocationUtil.deserialize(spawn);
                var al = com.donutcore.utils.LocationUtil.deserialize(afk);
                if (sl != null && sl.getWorld()!=null && sl.getWorld().equals(t.getWorld()) && sl.distanceSquared(t.getLocation()) < 100*100) key = "FINDPLAYER.SPAWN";
                if (al != null && al.getWorld()!=null && al.getWorld().equals(t.getWorld()) && al.distanceSquared(t.getLocation()) < 100*100) key = "FINDPLAYER.AFK";
                player.sendMessage(TextUtil.apply(plugin.msg(key, "&7{player} location unknown"), Map.of("player", t.getName())));
                return true;
            }
            case "tpauto" -> {
                if (!cfg.getBoolean("COMMANDS.TPAUTO", true)) { disabled(player); return true; }
                String path = player.getUniqueId() + ".TPAUTO";
                boolean val = !plugin.getConfigManager().playerSettings().getBoolean(path, false);
                plugin.getConfigManager().playerSettings().set(path, val);
                plugin.getConfigManager().savePlayerSettings();
                player.sendMessage(TextUtil.color(plugin.msg(val ? "TPAUTO.ENABLED" : "TPAUTO.DISABLED", val ? "&7Enabled" : "&7Disabled")));
                SoundUtil.play(plugin, player, val ? "TPAUTO.ACTIVATE" : "TPAUTO.DEACTIVATE");
                return true;
            }
            case "nightvision", "nv" -> {
                if (!cfg.getBoolean("COMMANDS.NIGHT-VISION", true)) { disabled(player); return true; }
                if (player.hasPotionEffect(PotionEffectType.NIGHT_VISION)) {
                    player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                    player.sendMessage(TextUtil.color("&7Night vision disabled."));
                } else {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false, true));
                    player.sendMessage(TextUtil.color("&7Night vision enabled."));
                }
                return true;
            }
            case "phantom" -> {
                if (!cfg.getBoolean("COMMANDS.PHANTOM", true)) { disabled(player); return true; }
                String path = player.getUniqueId() + ".DISABLE_PHANTOM_SPAWN";
                boolean val = !plugin.getConfigManager().playerSettings().getBoolean(path, false);
                plugin.getConfigManager().playerSettings().set(path, val);
                plugin.getConfigManager().savePlayerSettings();
                player.sendMessage(TextUtil.color(plugin.msg(val ? "PHANTOM.ENABLED" : "PHANTOM.DISABLED", val ? "&7Phantoms disabled." : "&7Phantoms enabled.")));
                return true;
            }
            default -> { return false; }
        }
    }

    private void disabled(Player p) { p.sendMessage(TextUtil.color("&cThis command is disabled.")); }

    private int parseIntAmount(String raw) {
        String s = raw.trim().toUpperCase(Locale.ROOT);
        int mult = 1;
        if (s.endsWith("K")) { mult = 1_000; s = s.substring(0, s.length() - 1); }
        else if (s.endsWith("M")) { mult = 1_000_000; s = s.substring(0, s.length() - 1); }
        else if (s.endsWith("B")) { mult = 1_000_000_000; s = s.substring(0, s.length() - 1); }
        return (int) Math.round(Double.parseDouble(s) * mult);
    }
}
