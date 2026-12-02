package com.donutcore.utils;

import com.donutcore.DonutCore;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class SoundUtil {
    private SoundUtil() {}

    public static void play(DonutCore plugin, Player player, String path) {
        if (player == null || path == null) return;
        try {
            String raw = plugin.getConfigManager().sounds().getString(path, "");
            if (raw == null || raw.isBlank()) return;
            String[] parts = raw.split("\\|");
            String name = parts[0].trim();
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1f;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1f;
            String key = name.toLowerCase().replace("minecraft:", "").replace('.', '_').toUpperCase();
            try {
                Sound sound = Sound.valueOf(key);
                player.playSound(player.getLocation(), sound, volume, pitch);
            } catch (IllegalArgumentException ignored) {
                player.playSound(player.getLocation(), name.toLowerCase(), volume, pitch);
            }
        } catch (Exception ignored) {
        }
    }
}
