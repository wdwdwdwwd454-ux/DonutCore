package com.donutcore.utils;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ConfirmManager {
    public enum Type { PAY, BOUNTY, TPA_ACCEPT, HOME_DELETE, TEAM_DISBAND, TEAM_KICK }

    public static final class Pending {
        public final Type type;
        public final UUID actor;
        public final UUID target;
        public final double amount;
        public final String data;
        public Pending(Type type, UUID actor, UUID target, double amount, String data) {
            this.type = type; this.actor = actor; this.target = target; this.amount = amount; this.data = data;
        }
    }

    private final DonutCore plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public ConfirmManager(DonutCore plugin) { this.plugin = plugin; }

    public void set(UUID actor, Pending p) { pending.put(actor, p); }
    public Pending get(UUID actor) { return pending.get(actor); }
    public void clear(UUID actor) { pending.remove(actor); }

    public void openPayConfirm(Player player, OfflinePlayer target, double amount) {
        Pending p = new Pending(Type.PAY, player.getUniqueId(), target.getUniqueId(), amount, target.getName() == null ? "Player" : target.getName());
        set(player.getUniqueId(), p);
        var m = plugin.getConfigManager().menus();
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("confirm:pay");
        Inventory inv = MenuUtil.create(holder, m.getInt("PAY-CONFIRM-MENU.SIZE", 27), m.getString("PAY-CONFIRM-MENU.TITLE", "&8Confirm Payment"));
        Map<String,String> ph = Map.of("player", p.data, "amount", plugin.getEconomyManager().format(amount));
        int cs = m.getInt("PAY-CONFIRM-MENU.CONFIRM-BUTTON.SLOT", 11);

        inv.setItem(11, ItemUtil.build(m.getString("PAY-CONFIRM-MENU.CANCEL-BUTTON.MATERIAL","RED_STAINED_GLASS_PANE"),
                m.getString("PAY-CONFIRM-MENU.CANCEL-BUTTON.TITLE","&cCancel"), m.getStringList("PAY-CONFIRM-MENU.CANCEL-BUTTON.LORE"), ph));
        holder.actions().put(11, "CANCEL");
        inv.setItem(13, ItemUtil.playerHead(target, m.getString("PAY-CONFIRM-MENU.PLAYER-BUTTON.TITLE","&#6BF18D{player}").replace("{player}", p.data),
                m.getStringList("PAY-CONFIRM-MENU.PLAYER-BUTTON.LORE"), ph));
        inv.setItem(15, ItemUtil.build(m.getString("PAY-CONFIRM-MENU.CONFIRM-BUTTON.MATERIAL","LIME_STAINED_GLASS_PANE"),
                m.getString("PAY-CONFIRM-MENU.CONFIRM-BUTTON.TITLE","&#6BF18DConfirm"), m.getStringList("PAY-CONFIRM-MENU.CONFIRM-BUTTON.LORE"), ph));
        holder.actions().put(15, "CONFIRM");

        player.openInventory(inv);
    }

    public void openBountyConfirm(Player player, OfflinePlayer target, double amount) {
        Pending p = new Pending(Type.BOUNTY, player.getUniqueId(), target.getUniqueId(), amount, target.getName() == null ? "Player" : target.getName());
        set(player.getUniqueId(), p);
        var m = plugin.getConfigManager().menus();
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("confirm:bounty");
        Inventory inv = MenuUtil.create(holder, m.getInt("BOUNTY-CONFIRM-MENU.SIZE", 27), m.getString("BOUNTY-CONFIRM-MENU.TITLE", "&8Confirm Bounty"));
        Map<String,String> ph = Map.of("player", p.data, "amount", plugin.getEconomyManager().format(amount));
        inv.setItem(m.getInt("BOUNTY-CONFIRM-MENU.CANCEL-BUTTON.SLOT", 11), ItemUtil.build(m.getString("BOUNTY-CONFIRM-MENU.CANCEL-BUTTON.MATERIAL","RED_STAINED_GLASS_PANE"),
                m.getString("BOUNTY-CONFIRM-MENU.CANCEL-BUTTON.NAME","&cCancel"), m.getStringList("BOUNTY-CONFIRM-MENU.CANCEL-BUTTON.LORE"), ph));
        holder.actions().put(m.getInt("BOUNTY-CONFIRM-MENU.CANCEL-BUTTON.SLOT", 11), "CANCEL");
        inv.setItem(m.getInt("BOUNTY-CONFIRM-MENU.PLAYER-BUTTON.SLOT", 13), ItemUtil.playerHead(target,
                m.getString("BOUNTY-CONFIRM-MENU.PLAYER-BUTTON.NAME","&#6BF18D{player}").replace("{player}", p.data),
                m.getStringList("BOUNTY-CONFIRM-MENU.PLAYER-BUTTON.LORE"), ph));
        inv.setItem(m.getInt("BOUNTY-CONFIRM-MENU.CONFIRM-BUTTON.SLOT", 15), ItemUtil.build(m.getString("BOUNTY-CONFIRM-MENU.CONFIRM-BUTTON.MATERIAL","LIME_STAINED_GLASS_PANE"),
                m.getString("BOUNTY-CONFIRM-MENU.CONFIRM-BUTTON.NAME","&#6BF18DConfirm"), m.getStringList("BOUNTY-CONFIRM-MENU.CONFIRM-BUTTON.LORE"), ph));
        holder.actions().put(m.getInt("BOUNTY-CONFIRM-MENU.CONFIRM-BUTTON.SLOT", 15), "CONFIRM");
        player.openInventory(inv);
    }

    public void openTpaConfirm(Player target, Player sender, String hereOrEmpty) {
        Pending p = new Pending(Type.TPA_ACCEPT, target.getUniqueId(), sender.getUniqueId(), 0, hereOrEmpty == null ? "" : hereOrEmpty);
        set(target.getUniqueId(), p);
        var m = plugin.getConfigManager().menus();
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("confirm:tpa");
        String title = m.getString("TPA-CONFIRM-MENU.TITLE", "&8Confirm TPA").replace("{here}", hereOrEmpty == null ? "" : hereOrEmpty);
        Inventory inv = MenuUtil.create(holder, m.getInt("TPA-CONFIRM-MENU.SIZE", 27), title);
        Map<String,String> ph = Map.of("player", sender.getName(), "world", sender.getWorld().getName(), "ping", String.valueOf(getPing(sender)));
        int cancel = 11, confirm = 15;

        try { cancel = m.getInt("TPA-CONFIRM-MENU.BUTTONS.CANCEL.SLOT", 11); } catch (Exception ignored) {}
        try { confirm = m.getInt("TPA-CONFIRM-MENU.BUTTONS.CONFIRM.SLOT", 15); } catch (Exception ignored) {}
        inv.setItem(cancel, ItemUtil.build(m.getString("TPA-CONFIRM-MENU.BUTTONS.CANCEL.MATERIAL","RED_STAINED_GLASS_PANE"),
                m.getString("TPA-CONFIRM-MENU.BUTTONS.CANCEL.NAME","&cCancel"), m.getStringList("TPA-CONFIRM-MENU.BUTTONS.CANCEL.LORE"), ph));
        holder.actions().put(cancel, "CANCEL");
        inv.setItem(confirm, ItemUtil.build(m.getString("TPA-CONFIRM-MENU.BUTTONS.CONFIRM.MATERIAL","LIME_STAINED_GLASS_PANE"),
                m.getString("TPA-CONFIRM-MENU.BUTTONS.CONFIRM.NAME","&#6BF18DConfirm"), m.getStringList("TPA-CONFIRM-MENU.BUTTONS.CONFIRM.LORE"), ph));
        holder.actions().put(confirm, "CONFIRM");
        int pslot = 13;
        inv.setItem(pslot, ItemUtil.playerHead(sender, m.getString("TPA-CONFIRM-MENU.BUTTONS.PLAYER.NAME","&#6BF18DPlayer").replace("{player}", sender.getName()),
                m.getStringList("TPA-CONFIRM-MENU.BUTTONS.PLAYER.LORE"), ph));
        target.openInventory(inv);
    }

    public boolean confirm(Player actor) {
        Pending p = pending.remove(actor.getUniqueId());
        if (p == null) return false;
        switch (p.type) {
            case PAY -> {
                Player target = Bukkit.getPlayer(p.target);
                if (target == null) { actor.sendMessage(TextUtil.color("&cPlayer is offline.")); return false; }
                plugin.getEconomyManager().ensureProfile(actor);
                plugin.getEconomyManager().ensureProfile(target);
                boolean ok = plugin.getEconomyManager().pay(actor.getUniqueId(), target.getUniqueId(), p.amount);
                if (!ok) {
                    actor.sendMessage(TextUtil.color(plugin.msg("BALANCE.PAY.NOT-ENOUGH-MONEY", "&cNot enough money.")));
                } else {
                    String fmt = plugin.getEconomyManager().format(p.amount);
                    actor.sendMessage(TextUtil.apply(plugin.msg("BALANCE.PAY.SUCCESS-SENDER", "&7Paid {player} ${amount}"), Map.of("player", target.getName(), "amount", fmt)));
                    target.sendMessage(TextUtil.apply(plugin.msg("BALANCE.PAY.SUCCESS-RECEIVER", "&7Received ${amount} from {player}"), Map.of("player", actor.getName(), "amount", fmt)));
                }
                return ok;
            }
            case BOUNTY -> {
                OfflinePlayer target = Bukkit.getOfflinePlayer(p.target);
                return plugin.getBountyManager().add(actor, target, p.amount);
            }
            case TPA_ACCEPT -> {
                Player sender = Bukkit.getPlayer(p.target);
                return plugin.getTpaManager().accept(actor, sender);
            }
            default -> { return false; }
        }
    }

    private int getPing(Player p) { try { return p.getPing(); } catch (Throwable t) { return 0; } }
}
