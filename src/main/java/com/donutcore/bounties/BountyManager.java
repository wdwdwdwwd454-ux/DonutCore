package com.donutcore.bounties;

import com.donutcore.DonutCore;
import com.donutcore.menus.MenuManager;
import com.donutcore.utils.ItemUtil;
import com.donutcore.utils.MenuUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

public final class BountyManager {
    private final DonutCore plugin;
    public BountyManager(DonutCore plugin) { this.plugin = plugin; }

    public void openList(Player player) {
        var m = plugin.getConfigManager().menus();
        MenuManager.MenuHolder holder = new MenuManager.MenuHolder("bounties");
        Inventory inv = MenuUtil.create(holder, m.getInt("BOUNTIES-MENU.SIZE", 54), m.getString("BOUNTIES-MENU.TITLE", "&8Bounties"));
        String sql = "SELECT b.uuid, SUM(b.price) as total, p.username FROM bounties b LEFT JOIN profiles p ON p.uuid=b.uuid GROUP BY b.uuid ORDER BY total DESC LIMIT 45";
        int slot = 0;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next() && slot < 45) {
                String uuid = rs.getString("uuid");
                double total = rs.getDouble("total");
                String name = rs.getString("username");
                if (name == null) name = uuid.substring(0, 8);
                OfflinePlayer op = Bukkit.getOfflinePlayer(UUID.fromString(uuid));
                Map<String,String> ph = Map.of("player", name, "price", plugin.getEconomyManager().format(total));
                var item = ItemUtil.playerHead(op,
                        m.getString("BOUNTIES-MENU.BOUNTY-BUTTON.NAME", "&#6BF18D{player}"),
                        m.getStringList("BOUNTIES-MENU.BOUNTY-BUTTON.LORE"), ph);
                inv.setItem(slot++, item);
            }
        } catch (Exception ignored) {}
        int rslot = m.getInt("BOUNTIES-MENU.REFRESH-BUTTON.SLOT", 49);
        if (rslot >= 0 && rslot < inv.getSize()) {
            inv.setItem(rslot, ItemUtil.build(m.getString("BOUNTIES-MENU.REFRESH-BUTTON.MATERIAL","SKELETON_SKULL"),
                    m.getString("BOUNTIES-MENU.REFRESH-BUTTON.NAME","&#6BF18DBounties"),
                    m.getStringList("BOUNTIES-MENU.REFRESH-BUTTON.LORE"), Map.of()));
            holder.actions().put(rslot, "REFRESH");
        }
        player.openInventory(inv);
    }

    public double getTotal(String uuid) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT COALESCE(SUM(price),0) FROM bounties WHERE uuid=?")) {
            ps.setString(1, uuid);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getDouble(1); }
        } catch (Exception ignored) {}
        return 0;
    }

    public boolean add(Player setter, OfflinePlayer target, double amount) {
        if (amount < 1) { setter.sendMessage(TextUtil.color(plugin.msg("BOUNTY.MINIMUM-PRICE","&cMinimum price is $1.00."))); return false; }
        if (target.getUniqueId().equals(setter.getUniqueId())) { setter.sendMessage(TextUtil.color(plugin.msg("BOUNTY.CANT-SELF-BOUNTY","&cYou can't do this yourself."))); return false; }
        plugin.getEconomyManager().ensureProfile(setter);
        if (plugin.getEconomyManager().getBalance(setter.getUniqueId()) < amount) { setter.sendMessage(TextUtil.color("&cNot enough money.")); return false; }
        plugin.getEconomyManager().addBalance(setter.getUniqueId(), -amount);
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("INSERT INTO bounties(id,uuid,price) VALUES(?,?,?)")) {
            ps.setString(1, UUID.randomUUID().toString());
            ps.setString(2, target.getUniqueId().toString());
            ps.setDouble(3, amount);
            ps.executeUpdate();
        } catch (Exception e) { return false; }
        String tname = target.getName() == null ? "Player" : target.getName();
        double total = getTotal(target.getUniqueId().toString());
        String msg = total > amount ? plugin.msg("BOUNTY.INCREASED","&#6BF18DThe bounty for {player} has been increased by ${price}!")
                : plugin.msg("BOUNTY.NEW","&#6BF18DA new bounty of ${price} has been placed on {player}!");
        Bukkit.broadcastMessage(TextUtil.apply(msg, Map.of("player", tname, "price", plugin.getEconomyManager().format(amount))));
        if (target.isOnline()) {
            Player tp = target.getPlayer();
            boolean alerts = plugin.getConfigManager().playerSettings().getBoolean(target.getUniqueId() + ".BOUNTY_ALERTS", true);
            if (tp != null && alerts) tp.sendMessage(TextUtil.apply(plugin.msg("BOUNTY.ALERT","&#6BF18DYou have a new bounty from {who} for ${price}"),
                    Map.of("who", setter.getName(), "price", plugin.getEconomyManager().format(amount))));
        }
        return true;
    }

    public void claim(Player killer, Player victim) {
        double total = getTotal(victim.getUniqueId().toString());
        if (total <= 0) return;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("DELETE FROM bounties WHERE uuid=?")) {
            ps.setString(1, victim.getUniqueId().toString());
            ps.executeUpdate();
        } catch (Exception ignored) {}
        plugin.getEconomyManager().addBalance(killer.getUniqueId(), total);
        killer.sendMessage(TextUtil.apply(plugin.msg("BOUNTY.CLAIM-SUCCESS","&7You received &#37BFF9${amount}&7 for killing &c{player}&7."),
                Map.of("amount", plugin.getEconomyManager().format(total), "player", victim.getName())));
    }
}
