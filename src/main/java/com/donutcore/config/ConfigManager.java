package com.donutcore.config;

import com.donutcore.DonutCore;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

public final class ConfigManager {
    private final DonutCore plugin;
    private final Map<String, FileConfiguration> configs = new HashMap<>();

    public static final String CONFIG = "config.yml";
    public static final String MENUS = "menus.yml";
    public static final String MESSAGES = "messages.yml";
    public static final String WORTH = "worth.yml";
    public static final String SHOP = "shop.yml";
    public static final String SCOREBOARD = "scoreboard.yml";
    public static final String RTP = "rtp.yml";
    public static final String SOUNDS = "sounds.yml";
    public static final String DATABASE = "database.yml";
    public static final String DEATH_MESSAGES = "death-messages.yml";
    public static final String BILLFORD = "billford.yml";
    public static final String AMETHYST_TOOLS = "amethyst-tools.yml";
    public static final String COMMANDS = "commands.yml";

    private final String[] names = {
            CONFIG, MESSAGES, MENUS, SHOP, WORTH, SCOREBOARD, RTP, SOUNDS, DATABASE, DEATH_MESSAGES, BILLFORD, AMETHYST_TOOLS, COMMANDS
    };

    public ConfigManager(DonutCore plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        plugin.getDataFolder().mkdirs();
        new File(plugin.getDataFolder(), "shops").mkdirs();
        for (String name : names) {
            copyIfMissing(name);
            configs.put(name, YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), name)));
        }
        copyIfMissing("shops/example-extra-shop.yml");
        copyIfMissing("data/economy.db");
        reloadPlayerSettings();
    }

    public void reload() {
        for (String name : names) {
            configs.put(name, YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), name)));
        }
        reloadPlayerSettings();
    }

    private void copyIfMissing(String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (file.exists()) return;
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        try (InputStream in = plugin.getResource(name)) {
            if (in == null) return;
            Files.copy(in, file.toPath());
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to copy default " + name + ": " + e.getMessage());
        }
    }

    public FileConfiguration get(String name) {
        return configs.get(name);
    }

    public FileConfiguration config() { return get(CONFIG); }
    public FileConfiguration menus() { return get(MENUS); }
    public FileConfiguration messages() { return get(MESSAGES); }
    public FileConfiguration worth() { return get(WORTH); }
    public FileConfiguration shop() { return get(SHOP); }
    public FileConfiguration scoreboard() { return get(SCOREBOARD); }
    public FileConfiguration rtp() { return get(RTP); }
    public FileConfiguration sounds() { return get(SOUNDS); }
    public FileConfiguration database() { return get(DATABASE); }
    public FileConfiguration deathMessages() { return get(DEATH_MESSAGES); }
    public FileConfiguration billford() { return get(BILLFORD); }
    public FileConfiguration amethystTools() { return get(AMETHYST_TOOLS); }
    public FileConfiguration commands() { return get(COMMANDS); }

    private File playerSettingsFile;
    private FileConfiguration playerSettings;

    public void reloadPlayerSettings() {
        playerSettingsFile = new File(plugin.getDataFolder(), "player-settings.yml");
        if (!playerSettingsFile.exists()) {
            try {
                playerSettingsFile.getParentFile().mkdirs();
                playerSettingsFile.createNewFile();
            } catch (IOException ignored) {
            }
        }
        playerSettings = YamlConfiguration.loadConfiguration(playerSettingsFile);
    }

    public FileConfiguration playerSettings() {
        if (playerSettings == null) reloadPlayerSettings();
        return playerSettings;
    }

    public void savePlayerSettings() {
        if (playerSettings == null || playerSettingsFile == null) return;
        try {
            playerSettings.save(playerSettingsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save player-settings.yml: " + e.getMessage());
        }
    }
}
