package com.donutcore.tools;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class AmethystToolCommand implements CommandExecutor {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private final DonutCore plugin;
    private final AmethystToolsManager tools;

    public AmethystToolCommand(DonutCore plugin, AmethystToolsManager tools) {
        this.plugin = plugin;
        this.tools = tools;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "give" -> {
                if (!sender.hasPermission("donutcore.tools.admin")) { sender.sendMessage(TextUtil.color("&cNo permission.")); return true; }
                if (args.length < 2) { sender.sendMessage(TextUtil.color("&cUsage: /tools give <player> [type] [seconds]")); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { sender.sendMessage(TextUtil.color("&cPlayer not found.")); return true; }
                if (args.length == 2) {
                    sendToolPrompt(sender, target.getName());
                    return true;
                }
                String type = args[2].toLowerCase();
                int seconds = args.length > 3 ? parseDurationSeconds(args[3], plugin.getConfigManager().amethystTools().getInt("settings.default-time-seconds", 86400))
                        : plugin.getConfigManager().amethystTools().getInt("settings.default-time-seconds", 86400);
                ItemStack item = tools.create(type, target, seconds);
                if (item == null) { sender.sendMessage(TextUtil.color("&cUnknown tool type. Use /tools give " + target.getName() + " to list types.")); return true; }
                target.getInventory().addItem(item);
                sender.sendMessage(TextUtil.color("&#6BF18DGave &f" + type + " &7(" + formatTime(seconds) + ") &7to &f" + target.getName()));
                target.sendMessage(TextUtil.color("&#6BF18DYou received an amethyst tool &7(" + type + ", " + formatTime(seconds) + ")&7."));
            }
            case "list" -> {
                ConfigurationSection sec = plugin.getConfigManager().amethystTools().getConfigurationSection("tools");
                sender.sendMessage(TextUtil.color("&#6BF18DAmethyst Tools:"));
                if (sec != null) for (String key : sec.getKeys(false)) sender.sendMessage(TextUtil.color("&7- &f" + key));
            }
            case "reload" -> {
                if (!sender.hasPermission("donutcore.tools.admin")) { sender.sendMessage(TextUtil.color("&cNo permission.")); return true; }
                plugin.getConfigManager().reload();
                sender.sendMessage(TextUtil.color("&#6BF18DAmethyst tools config reloaded."));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendToolPrompt(CommandSender sender, String targetName) {
        ConfigurationSection sec = plugin.getConfigManager().amethystTools().getConfigurationSection("tools");
        if (sec == null || sec.getKeys(false).isEmpty()) {
            sender.sendMessage(TextUtil.color("&cNo amethyst tools configured."));
            return;
        }
        sender.sendMessage(TextUtil.color("&#6BF18DAmethyst Tools &7- click a tool to give to &f" + targetName + "&7:"));
        for (String key : sec.getKeys(false)) {
            String cmd = "/tools give " + targetName + " " + key;
            String line = TextUtil.color("&7- &f" + key + " &8(click)");
            try {
                Component comp = LEGACY.deserialize(line)
                        .clickEvent(ClickEvent.suggestCommand(cmd))
                        .hoverEvent(HoverEvent.showText(LEGACY.deserialize(TextUtil.color("&7Click to run: &f" + cmd))));
                sender.sendMessage(comp);
            } catch (Throwable t) {
                sender.sendMessage(TextUtil.color("&7- &f" + key + " &8(" + cmd + ")"));
            }
        }
    }

    private void sendHelp(CommandSender s) {
        s.sendMessage(TextUtil.color("&#6BF18DAmethyst Tools &7- &f/tools give <player> [type] [seconds] | list | reload"));
    }

    private int parseDurationSeconds(String s, int def) {
        if (s == null || s.isBlank()) return def;
        String in = s.trim().toLowerCase();
        try {
            if (in.endsWith("d")) return Integer.parseInt(in.substring(0, in.length() - 1)) * 86400;
            if (in.endsWith("h")) return Integer.parseInt(in.substring(0, in.length() - 1)) * 3600;
            if (in.endsWith("m")) return Integer.parseInt(in.substring(0, in.length() - 1)) * 60;
            if (in.endsWith("s")) return Integer.parseInt(in.substring(0, in.length() - 1));
            return Integer.parseInt(in);
        } catch (Exception e) { return def; }
    }

    private String formatTime(long seconds) {
        long d = seconds / 86400;
        long h = (seconds % 86400) / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }
}