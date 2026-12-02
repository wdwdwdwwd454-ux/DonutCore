package com.donutcore.economy;

import com.donutcore.DonutCore;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Map;

public final class EconomyCommand implements CommandExecutor {
    private final DonutCore plugin;

    public EconomyCommand(DonutCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        try {
            return switch (name) {
                case "balance" -> balance(sender, args);
                case "pay" -> pay(sender, args);
                case "worth" -> worth(sender, args);
                case "sell", "sellall" -> sell(sender);
                case "eco" -> eco(sender, args);
                default -> false;
            };
        } catch (Exception e) {
            plugin.getLogger().warning("Economy command error: " + e.getMessage());
            sender.sendMessage(TextUtil.color("&cAn error occurred."));
            return true;
        }
    }

    private boolean eco(CommandSender sender, String[] args) {
        if (!sender.hasPermission("economy.admin")) {
            sender.sendMessage(TextUtil.color("&cNo permission."));
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(TextUtil.color("&cUsage: /eco <give|take> <player> <amount>"));
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (!action.equals("give") && !action.equals("take")) {
            sender.sendMessage(TextUtil.color("&cUsage: /eco <give|take> <player> <amount>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(TextUtil.color("&cPlayer not found."));
            return true;
        }
        double amount;
        try {
            amount = parseAmount(args[2]);
        } catch (Exception e) {
            sender.sendMessage(TextUtil.color("&cInvalid amount."));
            return true;
        }
        if (!Double.isFinite(amount) || amount <= 0) {
            sender.sendMessage(TextUtil.color("&cAmount must be positive."));
            return true;
        }
        plugin.getEconomyManager().ensureProfile(target);
        if (action.equals("give")) {
            plugin.getEconomyManager().addBalance(target.getUniqueId(), amount);
            sender.sendMessage(TextUtil.color("&#6BF18DGave &f$" + TextUtil.formatMoneyPlain(amount) + " &7to &f" + target.getName() + "&7. Balance: &f$" + plugin.getEconomyManager().format(plugin.getEconomyManager().getBalance(target.getUniqueId()))));
            target.sendMessage(TextUtil.color("&#6BF18DYou received &f$" + TextUtil.formatMoneyPlain(amount) + "&7 from an admin."));
        } else {
            double current = plugin.getEconomyManager().getBalance(target.getUniqueId());
            double take = Math.min(amount, current);
            plugin.getEconomyManager().setBalance(target.getUniqueId(), current - take);
            sender.sendMessage(TextUtil.color("&#6BF18DTook &f$" + TextUtil.formatMoneyPlain(take) + " &7from &f" + target.getName() + "&7. Balance: &f$" + plugin.getEconomyManager().format(plugin.getEconomyManager().getBalance(target.getUniqueId()))));
            target.sendMessage(TextUtil.color("&c$" + TextUtil.formatMoneyPlain(take) + " &7was taken from your balance by an admin."));
        }
        return true;
    }

    private boolean balance(CommandSender sender, String[] args) {
        if (args.length >= 1 && sender.hasPermission("economy.admin")) {
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target != null) {
                plugin.getEconomyManager().ensureProfile(target);
                double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
                sender.sendMessage(TextUtil.apply(plugin.msg("BALANCE.OTHER-BALANCE", "&#37BFF9{player} &7has &a${amount}&7"),
                        Map.of("player", target.getName(), "amount", plugin.getEconomyManager().format(bal))));
                return true;
            }
        }
        if (!(sender instanceof Player player)) return true;
        plugin.getEconomyManager().ensureProfile(player);
        double bal = plugin.getEconomyManager().getBalance(player.getUniqueId());
        player.sendMessage(TextUtil.apply(plugin.msg("BALANCE.YOUR-BALANCE", "&7You have &a${amount}&7"),
                Map.of("amount", plugin.getEconomyManager().format(bal))));
        return true;
    }

    private boolean pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length != 2) {
            player.sendMessage(TextUtil.color("&cUsage: /pay <player> <amount>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            player.sendMessage(TextUtil.color("&cPlayer not found."));
            return true;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(TextUtil.color(plugin.msg("BALANCE.PAY.CANT-PAY-SELF", "&cYou cannot pay yourself.")));
            SoundUtil.play(plugin, player, "COMMANDS.ERROR");
            return true;
        }

        boolean targetAccepts = plugin.getConfigManager().playerSettings().getBoolean(target.getUniqueId() + ".PAYMENTS", true);
        if (!targetAccepts) {
            player.sendMessage(TextUtil.color(plugin.msg("BALANCE.PAY.TARGET-DISABLED-PAYMENTS", "&cThe target player has the payments disabled.")));
            SoundUtil.play(plugin, player, "COMMANDS.ERROR");
            return true;
        }
        double amount;
        try {
            amount = parseAmount(args[1]);
        } catch (Exception e) {
            player.sendMessage(TextUtil.color(plugin.msg("BALANCE.PAY.INVALID-AMOUNT", "&cInvalid amount.")));
            SoundUtil.play(plugin, player, "COMMANDS.ERROR");
            return true;
        }
        if (amount <= 0) {
            player.sendMessage(TextUtil.color(plugin.msg("BALANCE.PAY.MUST-BE-POSITIVE", "&cThe amount must be positive.")));
            SoundUtil.play(plugin, player, "COMMANDS.ERROR");
            return true;
        }
        plugin.getEconomyManager().ensureProfile(player);
        plugin.getEconomyManager().ensureProfile(target);
        boolean confirmMenu = plugin.getConfigManager().playerSettings().getBoolean(player.getUniqueId() + ".PAY_CONFIRM_MENUS", false);
        if (confirmMenu && plugin.getConfirmManager() != null) {
            plugin.getConfirmManager().openPayConfirm(player, target, amount);
            return true;
        }
        boolean ok = plugin.getEconomyManager().pay(player.getUniqueId(), target.getUniqueId(), amount);
        if (!ok) {
            player.sendMessage(TextUtil.color(plugin.msg("BALANCE.PAY.NOT-ENOUGH-MONEY", "&cYou don't have enough money.")));
            SoundUtil.play(plugin, player, "COMMANDS.ERROR");
            return true;
        }
        String fmt = plugin.getEconomyManager().format(amount);
        player.sendMessage(TextUtil.apply(plugin.msg("BALANCE.PAY.SUCCESS-SENDER", "&7You paid &#37BFF9{player} &a${amount}&7"),
                Map.of("player", target.getName(), "amount", fmt)));
        SoundUtil.play(plugin, player, "PAY.SUCCESS-SENDER");
        boolean targetAlerts = plugin.getConfigManager().playerSettings().getBoolean(target.getUniqueId() + ".PAY_ALERTS", true);
        if (targetAlerts) {
            target.sendMessage(TextUtil.apply(plugin.msg("BALANCE.PAY.SUCCESS-RECEIVER", "&#37BFF9{player}&7 paid you &a${amount}"),
                    Map.of("player", player.getName(), "amount", fmt)));
            SoundUtil.play(plugin, target, "PAY.SUCCESS-RECEIVER");
        }
        return true;
    }

    private boolean worth(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return true;
        Material mat;
        int amount = 1;
        if (args.length > 0) {
            mat = Material.matchMaterial(args[0]);
        } else {
            ItemStack hand = player.getInventory().getItemInMainHand();
            mat = hand.getType();
            amount = Math.max(1, hand.getAmount());
        }
        if (mat == null || mat.isAir()) {
            player.sendMessage(TextUtil.color(plugin.msg("WORTH.NO-SELLABLE", "&cThis item is not sellable.")));
            return true;
        }
        double unit = plugin.getEconomyManager().worthOf(mat);
        if (unit <= 0) {
            player.sendMessage(TextUtil.color(plugin.msg("WORTH.NO-SELLABLE", "&cThis item is not sellable.")));
            return true;
        }
        String itemName = mat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        String unitFmt = TextUtil.formatMoneyPlain(unit);
        String totalFmt = TextUtil.formatMoneyPlain(unit * amount);
        if (args.length == 0 && amount > 1) {
            player.sendMessage(TextUtil.apply(plugin.msg("WORTH.HAND-ITEM", "&#37BFF9%amount% %item% &7is worth &#6BF18D%total%$"),
                    Map.of("amount", String.valueOf(amount), "item", itemName, "total", totalFmt, "price", totalFmt)));
        } else {
            player.sendMessage(TextUtil.apply(plugin.msg("WORTH.DEFAULT", "&#37BFF9%item% &7is worth &#6BF18D%amount%$"),
                    Map.of("item", itemName, "amount", unitFmt, "price", unitFmt)));
        }
        return true;
    }

    private boolean sell(CommandSender sender) {
        if (!(sender instanceof Player player)) return true;
        plugin.getEconomyManager().ensureProfile(player);
        double total = 0D;
        int count = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType().isAir()) continue;
            double worth = plugin.getEconomyManager().worthOf(item.getType());
            if (worth <= 0D) continue;
            total += worth * item.getAmount();
            count += item.getAmount();
            inv.setItem(i, null);
        }
        if (count <= 0 || total <= 0D) {
            player.sendMessage(TextUtil.color("&cNo sellable items found."));
            return true;
        }
        plugin.getEconomyManager().addBalance(player.getUniqueId(), total);
        player.sendMessage(TextUtil.apply(plugin.getConfigManager().config().getString("SETTINGS.SELL-MESSAGE", "&#6BF18D+$%price%"),
                Map.of("price", plugin.getEconomyManager().format(total))));
        return true;
    }

    private double parseAmount(String raw) {
        String s = raw.trim().toUpperCase(Locale.ROOT);
        double mult = 1D;
        if (s.endsWith("K")) { mult = 1_000D; s = s.substring(0, s.length() - 1); }
        else if (s.endsWith("M")) { mult = 1_000_000D; s = s.substring(0, s.length() - 1); }
        else if (s.endsWith("B")) { mult = 1_000_000_000D; s = s.substring(0, s.length() - 1); }
        return Double.parseDouble(s) * mult;
    }
}
