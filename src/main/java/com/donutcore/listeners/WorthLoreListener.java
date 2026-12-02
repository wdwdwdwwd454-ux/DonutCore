package com.donutcore.listeners;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class WorthLoreListener implements Listener {
    private final DonutCore plugin;
    public WorthLoreListener(DonutCore plugin){ this.plugin = plugin; }

    @EventHandler
    public void onOpen(InventoryOpenEvent e){
        if (!(e.getPlayer() instanceof org.bukkit.entity.Player p)) return;
        if (!plugin.getConfigManager().config().getBoolean("WORTH-LORE.ENABLED", true)) return;
        boolean show = plugin.getConfigManager().playerSettings().getBoolean(p.getUniqueId()+".WORTH_DISPLAY", true);
        if (!show) return;
        for (ItemStack it : p.getInventory().getContents()) apply(it);
    }

    private void apply(ItemStack it){
        if (it == null || it.getType().isAir()) return;
        double worth = plugin.getEconomyManager().worthOf(it.getType());
        if (worth <= 0) return;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        String fmt = plugin.getConfigManager().config().getString("WORTH-LORE.FORMAT", "&7Worth: &#6BF18D%amount%$");
        String value = TextUtil.formatMoneyPlain(worth);
        String line = TextUtil.apply(fmt, Map.of("amount", value, "price", value));
        lore.removeIf(s -> s != null && (s.toLowerCase(java.util.Locale.ROOT).contains("worth:") || s.contains("Worth:")));
        lore.add(line);
        meta.setLore(lore);
        it.setItemMeta(meta);
    }
}
