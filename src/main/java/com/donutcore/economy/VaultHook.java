package com.donutcore.economy;

import com.donutcore.DonutCore;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.ServicePriority;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.UUID;

public final class VaultHook {
    private final DonutCore plugin;
    private Object economyProvider;
    private Class<?> economyClass;
    private Class<?> responseTypeClass;
    private Constructor<?> responseCtor;
    private Object successType;
    private Object failureType;

    public VaultHook(DonutCore plugin) { this.plugin = plugin; }

    public boolean setup() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) return false;
        try {
            economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            responseTypeClass = Class.forName("net.milkbowl.vault.economy.EconomyResponse$ResponseType");
            Class<?> responseClass = Class.forName("net.milkbowl.vault.economy.EconomyResponse");
            successType = Enum.valueOf((Class<? extends Enum>) responseTypeClass, "SUCCESS");
            failureType = Enum.valueOf((Class<? extends Enum>) responseTypeClass, "FAILURE");
            responseCtor = responseClass.getConstructor(double.class, double.class, responseTypeClass, String.class);
            InvocationHandler handler = this::invoke;
            Object economy = Proxy.newProxyInstance(economyClass.getClassLoader(), new Class<?>[]{economyClass}, handler);
            @SuppressWarnings({"unchecked", "rawtypes"})
            Class rawClass = economyClass;
            Bukkit.getServicesManager().register(rawClass, economy, plugin, ServicePriority.Normal);
            economyProvider = economy;
            plugin.getLogger().info("Vault economy hooked successfully.");
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("Vault economy setup failed: " + t.getMessage());
            return false;
        }
    }

    public boolean isEnabled() { return economyProvider != null; }

    private Object invoke(Object proxy, Method method, Object[] args) {
        String name = method.getName();
        Class<?> rt = method.getReturnType();
        try {
            switch (name) {
                case "isSupported": return true;
                case "fractionalDigits": return 0;
                case "format": return plugin.getEconomyManager().format(asDouble(args, 0));
                case "currencyNamePlural": return "Dollars";
                case "currencyNameSingular": return "Dollar";
                case "hasAccount": return resolve(args, playerIdx(args)) != null;
                case "createPlayerAccount": return true;
                case "getBalance": {
                    UUID u = resolve(args, playerIdx(args));
                    return u == null ? 0.0 : plugin.getEconomyManager().getBalance(u);
                }
                case "has": return has(args);
                case "withdrawPlayer": return withdraw(args);
                case "depositPlayer": return deposit(args);
                case "getBanks": return new ArrayList<>();
                case "createBank": return null;
                case "deleteBank": return false;
                case "bankBalance": return 0.0;
                case "bankHas": return false;
                case "bankWithdraw": return failure(0, 0, "Banks are not supported");
                case "bankDeposit": return failure(0, 0, "Banks are not supported");
                case "isBankOwner": return false;
                case "isBankMember": return false;
                default: return defaultReturn(rt);
            }
        } catch (Throwable t) {
            return defaultReturn(rt);
        }
    }

    private int playerIdx(Object[] args) {
        if (args == null || args.length < 2) return 0;

        if (args[1] instanceof Number) return 0;
        if (args[1] instanceof String) return 1;
        return 0;
    }

    private int amountIdx(Object[] args) {
        if (args == null || args.length == 0) return 0;
        return args.length - 1;
    }

    private UUID resolve(Object[] args, int idx) {
        if (args == null || idx < 0 || idx >= args.length || args[idx] == null) return null;
        String s = args[idx].toString();
        try { return UUID.fromString(s); } catch (Exception ignored) {}
        OfflinePlayer op = Bukkit.getOfflinePlayer(s);
        return op != null ? op.getUniqueId() : null;
    }

    private double asDouble(Object[] args, int idx) {
        if (args == null || idx < 0 || idx >= args.length || args[idx] == null) return 0;
        if (args[idx] instanceof Number n) return n.doubleValue();
        try { return Double.parseDouble(args[idx].toString()); } catch (Exception e) { return 0; }
    }

    private boolean has(Object[] args) {
        UUID u = resolve(args, playerIdx(args));
        double amt = asDouble(args, amountIdx(args));
        return u != null && plugin.getEconomyManager().getBalance(u) >= amt;
    }

    private Object withdraw(Object[] args) {
        UUID u = resolve(args, playerIdx(args));
        double amt = asDouble(args, amountIdx(args));
        if (u == null) return failure(amt, 0, "Player not found");
        double bal = plugin.getEconomyManager().getBalance(u);
        if (amt <= 0 || bal < amt) return failure(amt, bal, "Insufficient funds");
        double newBal = bal - amt;
        plugin.getEconomyManager().setBalance(u, newBal);
        return success(amt, newBal);
    }

    private Object deposit(Object[] args) {
        UUID u = resolve(args, playerIdx(args));
        double amt = asDouble(args, amountIdx(args));
        if (u == null || amt <= 0) return failure(amt, 0, "Invalid amount");
        plugin.getEconomyManager().addBalance(u, amt);
        double bal = plugin.getEconomyManager().getBalance(u);
        return success(amt, bal);
    }

    private Object success(double amount, double balance) {
        try { return responseCtor.newInstance(amount, balance, successType, null); }
        catch (Exception e) { return null; }
    }

    private Object failure(double amount, double balance, String msg) {
        try { return responseCtor.newInstance(amount, balance, failureType, msg); }
        catch (Exception e) { return null; }
    }

    private Object defaultReturn(Class<?> rt) {
        if (rt == boolean.class) return false;
        if (rt == void.class) return null;
        if (rt == double.class || rt == float.class) return 0.0;
        if (rt == int.class || rt == long.class || rt == short.class) return 0;
        return null;
    }
}