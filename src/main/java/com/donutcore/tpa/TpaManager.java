package com.donutcore.tpa;

import com.donutcore.DonutCore;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TpaManager {
    public enum Type { TO, HERE }

    public static final class Request {
        public final UUID sender;
        public final UUID target;
        public final Type type;
        public final long expiresAt;
        public Request(UUID sender, UUID target, Type type, long expiresAt) {
            this.sender = sender; this.target = target; this.type = type; this.expiresAt = expiresAt;
        }
    }

    private final DonutCore plugin;
    private final Map<UUID, Request> incoming = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> outgoing = new ConcurrentHashMap<>();

    public TpaManager(DonutCore plugin) { this.plugin = plugin; }

    public boolean send(Player sender, Player target, Type type) {
        if (sender.getUniqueId().equals(target.getUniqueId())) {
            sender.sendMessage(TextUtil.color(plugin.msg("TPA.CANNOT-INVITE-YOURSELF", "&cYou cannot invite yourself!")));
            return false;
        }
        Request existing = incoming.get(target.getUniqueId());
        if (existing != null && existing.sender.equals(sender.getUniqueId()) && existing.expiresAt > System.currentTimeMillis()) {
            sender.sendMessage(TextUtil.apply(plugin.msg("TPA.ALREADY-SENT", "&cYou have already sent the request to &6{player}."),
                    Map.of("player", target.getName())));
            return false;
        }
        String reqSetting = type == Type.TO ? "TPA_REQUESTS" : "TPA_HERE_REQUESTS";
        if (!plugin.getConfigManager().playerSettings().getBoolean(target.getUniqueId() + "." + reqSetting, true)) {
            sender.sendMessage(TextUtil.apply(plugin.msg("TPA.NOT-ACCEPTING-REQUESTS", "&cThis player is not accepting requests."), Map.of()));
            return false;
        }
        long exp = System.currentTimeMillis() + 60_000L;
        Request req = new Request(sender.getUniqueId(), target.getUniqueId(), type, exp);
        incoming.put(target.getUniqueId(), req);
        outgoing.put(sender.getUniqueId(), target.getUniqueId());
        String sentPath = type == Type.TO ? "TPA.INVITE-SENT" : "TPA.INVITE-HERE-SENT";
        String recvPath = type == Type.TO ? "TPA.REQUEST-RECEIVED" : "TPA.REQUEST-HERE-RECEIVED";
        sender.sendMessage(TextUtil.apply(plugin.msg(sentPath, "&eRequest sent to {player}"), Map.of("player", target.getName())));
        target.sendMessage(TextUtil.apply(plugin.msg(recvPath, "&eTPA request from {player}"), Map.of("player", sender.getName())));
        SoundUtil.play(plugin, sender, "TPA.REQUEST-SENT");
        SoundUtil.play(plugin, sender, "TPA.REQUEST-SENT-EXTRA");
        SoundUtil.play(plugin, target, "TPA.REQUEST-RECEIVED");
        return true;
    }

    public boolean accept(Player target, Player specificSenderOrNull) {
        Request req = incoming.get(target.getUniqueId());
        if (req == null || req.expiresAt < System.currentTimeMillis()) {
            incoming.remove(target.getUniqueId());
            String who = specificSenderOrNull == null ? "" : specificSenderOrNull.getName();
            target.sendMessage(TextUtil.apply(plugin.msg("TPA.NO-REQUEST", "&cNo request."), Map.of("player", who)));
            SoundUtil.play(plugin, target, "TPA.NO-REQUEST");
            return false;
        }
        if (specificSenderOrNull != null && !req.sender.equals(specificSenderOrNull.getUniqueId())) {
            target.sendMessage(TextUtil.apply(plugin.msg("TPA.NO-REQUEST", "&cNo request."), Map.of("player", specificSenderOrNull.getName())));
            SoundUtil.play(plugin, target, "TPA.NO-REQUEST");
            return false;
        }
        Player sender = Bukkit.getPlayer(req.sender);
        if (sender == null || !sender.isOnline()) {
            incoming.remove(target.getUniqueId());
            target.sendMessage(TextUtil.color("&cPlayer is no longer online."));
            return false;
        }
        incoming.remove(target.getUniqueId());
        outgoing.remove(req.sender);
        Player teleporting = req.type == Type.TO ? sender : target;
        Player destination = req.type == Type.TO ? target : sender;
        if (plugin.getTeleportUtil() != null) {
            plugin.getTeleportUtil().teleport(teleporting, destination.getLocation(), "TPA");
        } else {
            teleporting.teleport(destination.getLocation());
            teleporting.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully")));
        }
        target.sendMessage(TextUtil.apply(plugin.msg(req.type == Type.TO ? "TPA.ACCEPTED" : "TPA.ACCEPTED-HERE", "&aAccepted."), Map.of("player", sender.getName())));
        sender.sendMessage(TextUtil.apply(plugin.msg(req.type == Type.TO ? "TPA.YOUR-REQUEST-ACCEPTED" : "TPA.YOUR-REQUEST-HERE-ACCEPTED", "&aAccepted."), Map.of("player", target.getName())));
        return true;
    }

    public boolean deny(Player target, Player specificSenderOrNull) {
        Request req = incoming.get(target.getUniqueId());
        if (req == null) return false;
        if (specificSenderOrNull != null && !req.sender.equals(specificSenderOrNull.getUniqueId())) return false;
        incoming.remove(target.getUniqueId());
        outgoing.remove(req.sender);
        target.sendMessage(TextUtil.color("&7Request denied."));
        Player sender = Bukkit.getPlayer(req.sender);
        if (sender != null) sender.sendMessage(TextUtil.color("&cYour teleport request was denied."));
        return true;
    }

    public Request getIncoming(java.util.UUID target) { return incoming.get(target); }

    public boolean cancel(Player sender) {
        UUID targetId = outgoing.remove(sender.getUniqueId());
        if (targetId == null) return false;
        Request req = incoming.get(targetId);
        if (req != null && req.sender.equals(sender.getUniqueId())) incoming.remove(targetId);
        sender.sendMessage(TextUtil.color(plugin.msg("TPA.CANCELLED-REQUESTS", "&7You canceled your tpa requests.")));
        return true;
    }
}
