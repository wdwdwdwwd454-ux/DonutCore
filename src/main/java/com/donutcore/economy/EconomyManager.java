package com.donutcore.economy;

import com.donutcore.DonutCore;
import com.donutcore.config.ConfigManager;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;

public final class EconomyManager {
    private final DonutCore plugin;

    public EconomyManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public void ensureProfile(Player player) {
        plugin.getDatabaseManager().ensureProfile(player.getUniqueId(), player.getName());
    }

    public double getBalance(UUID uuid) {
        return plugin.getDatabaseManager().getMoney(uuid);
    }

    public void setBalance(UUID uuid, double amount) {
        plugin.getDatabaseManager().setMoney(uuid, Math.max(0D, amount));
    }

    public void addBalance(UUID uuid, double amount) {
        plugin.getDatabaseManager().addMoney(uuid, amount);
    }

    public boolean pay(UUID from, UUID to, double amount) {
        if (amount <= 0D || !Double.isFinite(amount)) return false;
        return plugin.getDatabaseManager().transferMoney(from, to, amount);
    }

    public double worthOf(Material material) {
        if (material == null || material.isAir()) return 0D;
        var worth = plugin.getConfigManager().worth();
        if (worth == null) return 0D;
        ConfigurationSection type = worth.getConfigurationSection("TYPE");
        if (type != null) {
            for (String category : type.getKeys(false)) {
                String path = "TYPE." + category + "." + material.name();
                if (worth.contains(path)) return worth.getDouble(path, 0D);
            }
        }
        return worth.getDouble("BLOCK-ITEMS." + material.name(), worth.getDouble("SETTINGS.WORTH-DEFAULT-VALUE", 0D));
    }

    public String format(double amount) {
        return com.donutcore.utils.TextUtil.formatMoney(amount);
    }
}
