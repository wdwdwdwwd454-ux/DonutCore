package com.donutcore.listeners;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public final class ChatListener implements Listener {
    private final DonutCore plugin;
    public ChatListener(DonutCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncChatEvent event) {
        if (!plugin.getConfigManager().config().getBoolean("SETTINGS.CHAT-FORMAT", true)) return;
        Player player = event.getPlayer();
        String format = plugin.getConfigManager().config().getString("CHAT-FORMAT.CHAT", "&f%player%&7: &f%message%");
        String rendered = plugin.getPlaceholderService() != null ? plugin.getPlaceholderService().apply(player, format) : TextUtil.color(format);

        rendered = rendered.replace("%player%", player.getName()).replace("%message%", "%message%");
        String prefix = rendered.contains("%message%") ? rendered.substring(0, rendered.indexOf("%message%")) : rendered;
        String suffix = rendered.contains("%message%") ? rendered.substring(rendered.indexOf("%message%") + "%message%".length()) : "";
        LegacyComponentSerializer leg = LegacyComponentSerializer.legacySection();
        event.renderer((source, sourceDisplayName, message, viewer) ->
                leg.deserialize(prefix).append(message).append(leg.deserialize(suffix)));
    }
}
