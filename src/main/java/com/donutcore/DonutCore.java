package com.donutcore;

import com.donutcore.billford.BillfordCommand;
import com.donutcore.commands.AdminCommand;
import com.donutcore.utils.ConfirmManager;
import com.donutcore.commands.ExtraCommand;
import com.donutcore.billford.BillfordManager;
import com.donutcore.bounties.BountyCommand;
import com.donutcore.bounties.BountyManager;
import com.donutcore.config.ConfigManager;
import com.donutcore.database.DatabaseManager;
import com.donutcore.economy.EconomyCommand;
import com.donutcore.economy.EconomyManager;
import com.donutcore.homes.HomeCommand;
import com.donutcore.homes.HomesManager;
import com.donutcore.leaderboards.LeaderboardManager;
import com.donutcore.listeners.CoreListener;
import com.donutcore.listeners.WorthLoreListener;
import com.donutcore.utils.CombatManager;
import com.donutcore.listeners.SpawnControlListener;
import com.donutcore.listeners.ChatListener;
import com.donutcore.menus.MenuManager;
import com.donutcore.portals.PortalManager;
import com.donutcore.progress.ProgressCommand;
import com.donutcore.tools.AmethystToolCommand;
import com.donutcore.tools.AmethystToolListener;
import com.donutcore.tools.AmethystToolsManager;
import com.donutcore.rtp.RtpCommand;
import com.donutcore.rtp.RtpManager;
import com.donutcore.scoreboard.ScoreboardManager;
import com.donutcore.sell.SellManager;
import com.donutcore.shop.ShopCommand;
import com.donutcore.shop.ShopManager;
import com.donutcore.spawn.SpawnManager;
import com.donutcore.teams.TeamCommand;
import com.donutcore.teams.TeamManager;
import com.donutcore.teams.TeamMenuListenerSupport;
import com.donutcore.teams.TeamMenuManager;
import com.donutcore.tpa.TpaCommand;
import com.donutcore.tpa.TpaManager;
import com.donutcore.utils.TeleportUtil;
import com.donutcore.utils.PlaceholderService;
import com.donutcore.utils.TextUtil;
import com.donutcore.utils.LocationUtil;
import com.donutcore.warps.WarpCommand;
import com.donutcore.warps.WarpManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Map;

public final class DonutCore extends JavaPlugin {
    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private EconomyManager economyManager;
    private com.donutcore.economy.VaultHook vaultHook;
    private MenuManager menuManager;
    private HomesManager homesManager;
    private TeamManager teamManager;
    private TeamMenuManager teamMenuManager;
    private TeamMenuListenerSupport teamMenuListenerSupport;
    private RtpManager rtpManager;
    private SpawnManager spawnManager;
    private WarpManager warpManager;
    private TpaManager tpaManager;
    private ShopManager shopManager;
    private BountyManager bountyManager;
    private LeaderboardManager leaderboardManager;
    private BillfordManager billfordManager;
    private SellManager sellManager;
    private ScoreboardManager scoreboardManager;
    private TeleportUtil teleportUtil;
    private PortalManager portalManager;
    private ConfirmManager confirmManager;
    private CombatManager combatManager;
    private PlaceholderService placeholderService;
    private AfkToolCommand afkToolCommand;
    private EnderChestCommand enderChestCommand;
    private ProgressCommand progressCommand;
    private AmethystToolsManager amethystToolsManager;
    private int playtimeTask = -1;
    private int shardsTask = -1;
    private int keyallTask = -1;
    private int amethystToolTask = -1;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.configManager.loadAll();

        this.databaseManager = new DatabaseManager(this);
        if (!databaseManager.connect()) {
            getLogger().severe("Failed to connect database. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.economyManager = new EconomyManager(this);
        this.vaultHook = new com.donutcore.economy.VaultHook(this);
        this.vaultHook.setup();
        this.homesManager = new HomesManager(this);
        this.teamManager = new TeamManager(this);
        this.teamMenuManager = new TeamMenuManager(this, teamManager);
        this.teamMenuListenerSupport = new TeamMenuListenerSupport(this, teamManager, teamMenuManager);
        this.rtpManager = new RtpManager(this);
        this.spawnManager = new SpawnManager(this);
        this.warpManager = new WarpManager(this);
        this.tpaManager = new TpaManager(this);
        this.shopManager = new ShopManager(this);
        this.bountyManager = new BountyManager(this);
        this.leaderboardManager = new LeaderboardManager(this);
        this.billfordManager = new BillfordManager(this);
        this.sellManager = new SellManager(this);
        this.scoreboardManager = new ScoreboardManager(this);
        this.teleportUtil = new TeleportUtil(this);
        this.portalManager = new PortalManager(this);
        this.confirmManager = new ConfirmManager(this);
        this.placeholderService = new PlaceholderService(this);
        this.combatManager = new CombatManager(this);
        this.menuManager = new MenuManager(this);
        this.amethystToolsManager = new AmethystToolsManager(this);
        this.progressCommand = new ProgressCommand(this);

        getServer().getPluginManager().registerEvents(menuManager, this);
        getServer().getPluginManager().registerEvents(new CoreListener(this), this);
        getServer().getPluginManager().registerEvents(new WorthLoreListener(this), this);
        getServer().getPluginManager().registerEvents(teleportUtil, this);
        getServer().getPluginManager().registerEvents(portalManager, this);
        getServer().getPluginManager().registerEvents(combatManager, this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(new SpawnControlListener(this), this);
        this.afkToolCommand = new AfkToolCommand(this);
        getServer().getPluginManager().registerEvents(afkToolCommand, this);
        this.enderChestCommand = new EnderChestCommand(this);
        getServer().getPluginManager().registerEvents(enderChestCommand, this);
        getServer().getPluginManager().registerEvents(teamMenuListenerSupport, this);
        getServer().getPluginManager().registerEvents(new AmethystToolListener(this, amethystToolsManager), this);

        registerCommands();
        scoreboardManager.start();
        startTasks();
        if (amethystToolsManager != null) {
            amethystToolTask = Bukkit.getScheduler().runTaskTimer(this, () -> amethystToolsManager.tickTimers(), 20L, 20L).getTaskId();
        }

        getLogger().info("DonutCore enabled. Data: " + getDataFolder().getAbsolutePath());
    }

    @Override
    public void onDisable() {
        if (playtimeTask != -1) Bukkit.getScheduler().cancelTask(playtimeTask);
        if (shardsTask != -1) Bukkit.getScheduler().cancelTask(shardsTask);
        if (keyallTask != -1) Bukkit.getScheduler().cancelTask(keyallTask);
        if (amethystToolTask != -1) Bukkit.getScheduler().cancelTask(amethystToolTask);
        if (scoreboardManager != null) scoreboardManager.stop();
        if (afkToolCommand != null) afkToolCommand.stopTask();
        if (configManager != null) configManager.savePlayerSettings();
        if (databaseManager != null) databaseManager.close();
    }

    private void startTasks() {
        playtimeTask = Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                        "UPDATE profiles SET playtime=COALESCE(playtime,0)+1 WHERE uuid=?")) {
                    ps.setString(1, p.getUniqueId().toString());
                    ps.executeUpdate();
                } catch (Exception ignored) {}
            }
        }, 1200L, 1200L).getTaskId();


        if (configManager.config().getBoolean("SHARDS.EVERYWHERE.ENABLED", false)) {
            int everyMin = Math.max(1, configManager.config().getInt("SHARDS.EVERYWHERE.EVERY", configManager.config().getInt("SHARDS.EVERY", 1)));
            int amount = Math.max(0, configManager.config().getInt("SHARDS.EVERYWHERE.AMOUNT", configManager.config().getInt("SHARDS.AMOUNT", 1)));
            if (amount > 0) {
                shardsTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
                    List<String> excluded = configManager.config().getStringList("SHARDS.EVERYWHERE.EXCLUDED-WORLDS");
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        if (p.getWorld() != null && excluded.contains(p.getWorld().getName())) continue;
                        int give = amount;
                        databaseManager.runAsync(() -> {
                            try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                                    "UPDATE profiles SET shards=COALESCE(shards,0)+? WHERE uuid=?")) {
                                ps.setInt(1, give);
                                ps.setString(2, p.getUniqueId().toString());
                                ps.executeUpdate();
                            } catch (Exception ignored) {}
                        });
                        String msg = configManager.config().getString("SHARDS.RECEIVED", "&#A303F9+%amount% Shard");
                        p.sendMessage(TextUtil.apply(msg, Map.of("amount", String.valueOf(give), "shards", String.valueOf(give))));
                    }
                }, everyMin * 1200L, everyMin * 1200L).getTaskId();
            }
        }

        if (configManager.config().getBoolean("KEY-ALL.ENABLED", true)) {
            int every = Math.max(1, configManager.config().getInt("KEY-ALL.EVERY", 60));
            if (placeholderService != null) placeholderService.setKeyallNextAt(System.currentTimeMillis() + every * 60_000L);
            keyallTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
                for (String cmd : configManager.config().getStringList("KEY-ALL.COMMANDS")) {
                    if (cmd == null || cmd.isBlank()) continue;
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.startsWith("/") ? cmd.substring(1) : cmd);
                }
                for (String line : configManager.config().getStringList("KEY-ALL.MESSAGE")) {
                    if (line == null) continue;
                    Bukkit.broadcastMessage(TextUtil.color(line));
                }
                if (placeholderService != null) placeholderService.setKeyallNextAt(System.currentTimeMillis() + every * 60_000L);
            }, every * 1200L, every * 1200L).getTaskId();
        }
    }

    private void registerCommands() {
        EconomyCommand eco = new EconomyCommand(this);
        setExec("balance", eco);
        setExec("pay", eco);
        setExec("worth", eco);
        setExec("eco", eco);

        SellCommand sellCmd = new SellCommand(this, sellManager);
        setExec("sell", sellCmd);

        for (String cmd : List.of("homes", "settings", "stats", "serverinfo", "menu", "rules", "media", "leaderboard")) {
            setExec(cmd, menuManager);
        }

        setExec("home", new HomeCommand(this, homesManager));
        setExec("team", new TeamCommand(this, teamManager));
        setExec("rtp", new RtpCommand(this, rtpManager));
        setExec("spawn", spawnManager);
        setExec("afk", spawnManager);
        setExec("warp", new WarpCommand(this, warpManager));

        TpaCommand tpa = new TpaCommand(this, tpaManager);
        for (String c : List.of("tpa", "tpahere", "tpaccept", "tpdeny", "tpcancel")) setExec(c, tpa);

        setExec("shop", new ShopCommand(this, shopManager));
        setExec("bounty", new BountyCommand(this, bountyManager));
        setExec("billford", new BillfordCommand(this, billfordManager));
        setExec("confirm", (sender, command, label, args) -> {
            if (sender instanceof Player p) p.sendMessage(TextUtil.color("&7Nothing to confirm."));
            return true;
        });

        ExtraCommand extra = new ExtraCommand(this);
        for (String c : List.of("shards", "shardpay", "findplayer", "tpauto", "nightvision", "phantom")) setExec(c, extra);

        PluginCommand admin = getCommand("donutcore");
        if (admin != null) admin.setExecutor(new AdminCommand(this));

        setExec("setspawn", (sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("economy.admin")) { p.sendMessage(TextUtil.color("&cNo permission.")); return true; }
            this.getConfigManager().config().set("LOCATIONS.SPAWN-LOCATION", LocationUtil.serialize(p.getLocation()));
            try { this.getConfigManager().config().save(new java.io.File(this.getDataFolder(), "config.yml")); } catch (Exception ignored) {}
            p.sendMessage(TextUtil.color("&aSpawn location set."));
            return true;
        });
        setExec("setafk", (sender, command, label, args) -> {
            if (!(sender instanceof Player p)) return true;
            if (!p.hasPermission("economy.admin")) { p.sendMessage(TextUtil.color("&cNo permission.")); return true; }
            this.getConfigManager().config().set("LOCATIONS.AFK-LOCATION", LocationUtil.serialize(p.getLocation()));
            try { this.getConfigManager().config().save(new java.io.File(this.getDataFolder(), "config.yml")); } catch (Exception ignored) {}
            p.sendMessage(TextUtil.color("&aAFK location set."));
            return true;
        });
        setExec("afktool", afkToolCommand);
        setExec("ec", enderChestCommand);
        setExec("tools", new AmethystToolCommand(this, amethystToolsManager));
    }

    private void setExec(String name, org.bukkit.command.CommandExecutor executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) cmd.setExecutor(executor);
    }

    public ConfigManager getConfigManager() { return configManager; }
    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public MenuManager getMenuManager() { return menuManager; }
    public HomesManager getHomesManager() { return homesManager; }
    public TeamManager getTeamManager() { return teamManager; }
    public TeamMenuManager getTeamMenuManager() { return teamMenuManager; }
    public TeamMenuListenerSupport getTeamMenuListenerSupport() { return teamMenuListenerSupport; }
    public RtpManager getRtpManager() { return rtpManager; }
    public SpawnManager getSpawnManager() { return spawnManager; }
    public WarpManager getWarpManager() { return warpManager; }
    public TpaManager getTpaManager() { return tpaManager; }
    public ShopManager getShopManager() { return shopManager; }
    public BountyManager getBountyManager() { return bountyManager; }
    public LeaderboardManager getLeaderboardManager() { return leaderboardManager; }
    public BillfordManager getBillfordManager() { return billfordManager; }
    public SellManager getSellManager() { return sellManager; }
    public ScoreboardManager getScoreboardManager() { return scoreboardManager; }
    public TeleportUtil getTeleportUtil() { return teleportUtil; }
    public PortalManager getPortalManager() { return portalManager; }
    public ConfirmManager getConfirmManager() { return confirmManager; }
    public CombatManager getCombatManager() { return combatManager; }
    public PlaceholderService getPlaceholderService() { return placeholderService; }
    public ProgressCommand getProgressCommand() { return progressCommand; }
    public com.donutcore.economy.VaultHook getVaultHook() { return vaultHook; }
    public AmethystToolsManager getAmethystToolsManager() { return amethystToolsManager; }

    public String msg(String path, String def) {
        FileConfiguration m = configManager.messages();
        return m == null ? def : m.getString(path, def);
    }

    public String noPermissionMessage() {
        return msg("GENERAL.NO-PERMISSION", "&cNo permission.");
    }

    public String commandDisabledMessage() {
        return msg("GENERAL.COMMAND-DISABLED", "&cThis command is disabled.");
    }

    public boolean isFeatureEnabled(String feature) {
        FileConfiguration c = configManager.config();
        return c == null || c.getBoolean("FEATURES." + feature, c.getBoolean("COMMANDS." + feature, true));
    }

    public boolean isCommandEnabled(String command) {
        FileConfiguration cmd = configManager.commands();
        if (cmd != null && cmd.contains("commands." + command + ".enabled")) {
            return cmd.getBoolean("commands." + command + ".enabled", true);
        }
        FileConfiguration c = configManager.config();
        return c == null || c.getBoolean("COMMANDS." + command.toUpperCase(java.util.Locale.ROOT).replace('-', '_'), true);
    }

    public String commandPermission(String command, String def) {
        FileConfiguration cmd = configManager.commands();
        if (cmd != null) {
            String p = cmd.getString("commands." + command + ".permission", def);
            return p == null ? def : p;
        }
        return def;
    }

    public String formatMenuNumber(double number) {
        return TextUtil.formatCompact(number);
    }

    public static final class SellCommand implements org.bukkit.command.CommandExecutor {
        private final DonutCore plugin;
        private final SellManager sellManager;
        public SellCommand(DonutCore plugin, SellManager sellManager) { this.plugin = plugin; this.sellManager = sellManager; }
        @Override public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
            if (!(sender instanceof Player player)) return true;
            if (!plugin.isCommandEnabled("sell") || !plugin.isFeatureEnabled("SELL")) {
                player.sendMessage(TextUtil.color(plugin.commandDisabledMessage())); return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("all")) {
                sellManager.sellAll(player);
                return true;
            }
            sellManager.openSellMenu(player);
            return true;
        }
    }
}
