package com.donutcore.teams;

import com.donutcore.DonutCore;
import com.donutcore.utils.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;

public final class TeamCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final TeamManager teams;

    public TeamCommand(DonutCore plugin, TeamManager teams) {
        this.plugin = plugin;
        this.teams = teams;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.TEAM", true)) {
            player.sendMessage(TextUtil.color("&cThis command is disabled."));
            return true;
        }
        plugin.getEconomyManager().ensureProfile(player);
        if (args.length == 0) {
            TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
            if (t == null) player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team.")));
            else if (plugin.getTeamMenuManager() != null) plugin.getTeamMenuManager().openTeam(player);
            else player.sendMessage(TextUtil.color("&7Team: &#6BF18D" + t.name + " &7Members: " + t.members.size()));
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> {
                if (args.length < 2) { player.sendMessage(TextUtil.color("&cUsage: /team create <name>")); return true; }
                String name = args[1];
                int min = plugin.getConfigManager().config().getInt("TEAM.NAME-MIN-LENGTH", 4);
                int max = plugin.getConfigManager().config().getInt("TEAM.NAME-MAX-LENGTH", 6);
                if (name.length() < min || name.length() > max) { player.sendMessage(TextUtil.color("&cTeam name length must be " + min + "-" + max + ".")); return true; }
                for (String bad : plugin.getConfigManager().config().getStringList("TEAM.RESTRICTED-NAMES")) {
                    if (name.equalsIgnoreCase(bad)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.RESTRICTED-NAME", "&cThis team name is not allowed."))); return true; }
                }
                if (teams.getTeamByMember(player.getUniqueId()) != null) {
                    player.sendMessage(TextUtil.color(plugin.msg("TEAM.ALREADY-IN-TEAM", "&cYou are already in a team."))); return true;
                }
                if (teams.getTeamByName(name) != null) {
                    player.sendMessage(TextUtil.color(plugin.msg("TEAM.ALREADY-EXISTS", "&cYou cannot create a team with this name, it is already taken."))); return true;
                }
                if (teams.createTeam(name, player.getUniqueId())) player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-CREATED", "&#6BF18DTeam created.")));
                else player.sendMessage(TextUtil.color("&cCould not create team."));
            }
            case "invite" -> {
                if (args.length < 2) { player.sendMessage(TextUtil.color("&cUsage: /team invite <player>")); return true; }
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER", "&cYou are not the leader."))); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { player.sendMessage(TextUtil.color("&cPlayer not found.")); return true; }
                if (teams.getTeamByMember(target.getUniqueId()) != null) { player.sendMessage(TextUtil.apply(plugin.msg("TEAM.PLAYER-IN-TEAM", "&c{player} is already in a team."), Map.of("player", target.getName()))); return true; }
                if (!plugin.getConfigManager().playerSettings().getBoolean(target.getUniqueId() + ".TEAM_INVITES", true)) { player.sendMessage(TextUtil.apply(plugin.msg("TEAM.PLAYER-NO-INVITES", "&cThis player does not accept invitations."), Map.of())); return true; }
                int limit = plugin.getConfigManager().config().getInt("TEAM.LIMIT-MEMBERS", 10);
                if (t.members.size() >= limit) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-FULL", "&cTeam has reached the maximum members."))); return true; }
                teams.invite(target.getUniqueId(), t.id);
                player.sendMessage(TextUtil.apply(plugin.msg("TEAM.INVITE-SENT", "&eYou have invited {player} to join the team."), Map.of("player", target.getName())));
                target.sendMessage(TextUtil.apply(plugin.msg("TEAM.INVITED-TO-JOIN", "&7You have been invited to join the {team} team!"), Map.of("team", t.name)));
                target.sendMessage(TextUtil.apply(plugin.msg("TEAM.OR-TYPE-COMMAND", "&7or type &f{command}&7 to join."), Map.of("command", "/team join " + t.name)));
            }
            case "join" -> {
                if (args.length < 2) { player.sendMessage(TextUtil.color("&cUsage: /team join <team>")); return true; }
                TeamManager.TeamData targetTeam = teams.getTeamByName(args[1]);
                if (targetTeam == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-NOT-EXIST", "&cUser/team does not exist."))); return true; }
                String invitedTeam = teams.getInvite(player.getUniqueId());
                if (invitedTeam == null || !invitedTeam.equals(targetTeam.id)) { player.sendMessage(TextUtil.apply(plugin.msg("TEAM.NO-PENDING-INVITES", "&cYou have no pending invites for &6{team}&c."), Map.of("team", targetTeam.name))); return true; }
                if (teams.getTeamByMember(player.getUniqueId()) != null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.ALREADY-IN-TEAM", "&cYou are already in a team."))); return true; }
                if (teams.addMember(targetTeam.id, player.getUniqueId())) {
                    teams.clearInvite(player.getUniqueId());
                    player.sendMessage(TextUtil.apply(plugin.msg("TEAM.JOIN-SUCCESS", "&#6BF18DYou have joined to &e{team}."), Map.of("team", targetTeam.name)));
                    Bukkit.broadcastMessage(TextUtil.apply(plugin.msg("TEAM.JOINED-BROADCAST", "&#6BF18D{player} &ehas joined the team."), Map.of("player", player.getName())));
                } else {
                    player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-FULL", "&cTeam has reached the maximum members.")));
                }
            }
            case "kick" -> {
                if (args.length < 2) { player.sendMessage(TextUtil.color("&cUsage: /team kick <player>")); return true; }
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER", "&cYou are not the leader."))); return true; }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                if (target.getUniqueId().equals(player.getUniqueId())) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.CANT-KICK-SELF", "&cYou cannot kick yourself!"))); return true; }
                boolean inTeam = t.members.stream().anyMatch(m -> m.equalsIgnoreCase(target.getUniqueId().toString()));
                if (!inTeam) { player.sendMessage(TextUtil.apply(plugin.msg("TEAM.PLAYER-NOT-IN-TEAM", "&c{player} is not a member of your team."), Map.of("player", args[1]))); return true; }
                teams.removeMember(t.id, target.getUniqueId());
                player.sendMessage(TextUtil.apply(plugin.msg("TEAM.KICK-SUCCESS", "&#6BF18DSuccessfully kicked &7({player})."), Map.of("player", args[1])));
                if (target.isOnline() && target.getPlayer() != null) target.getPlayer().sendMessage(TextUtil.color(plugin.msg("TEAM.KICKED-FROM-TEAM", "&#6BF18DYou have been kicked from the team.")));
            }
            case "leave" -> {
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                if (player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color("&cLeader must disband the team.")); return true; }
                teams.removeMember(t.id, player.getUniqueId());
                player.sendMessage(TextUtil.color("&7You left the team."));
            }
            case "disband" -> {
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER", "&cYou are not the leader."))); return true; }
                teams.disband(t.id);
                player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-DISBANDED", "&7Team disbanded.")));
            }
            case "home" -> {
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                var loc = teams.getHome(t);
                if (loc == null || loc.getWorld() == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM-HOME", "&7Your team does not have a home."))); return true; }
                if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(player, loc, "TEAM-HOME");
                else { player.teleport(loc); player.sendMessage(TextUtil.color(plugin.msg("TELEPORT.SUCCESS", "&7You have been teleported successfully"))); }
            }
            case "sethome" -> {
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER", "&cYou are not the leader."))); return true; }
                teams.setHome(t.id, player.getLocation());
                player.sendMessage(TextUtil.color(plugin.msg("TEAM.TEAM-HOME-SET", "&7Team home set")));
            }
            case "pvp" -> {
                TeamManager.TeamData t = teams.getTeamByMember(player.getUniqueId());
                if (t == null) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NO-TEAM", "&cYou don't have a team."))); return true; }
                if (!player.getUniqueId().toString().equalsIgnoreCase(t.leader)) { player.sendMessage(TextUtil.color(plugin.msg("TEAM.NOT-LEADER", "&cYou are not the leader."))); return true; }
                try (var ps = plugin.getDatabaseManager().getConnection().prepareStatement("UPDATE teams SET pvp=? WHERE id=?")) {
                    ps.setBoolean(1, !t.pvp); ps.setString(2, t.id); ps.executeUpdate();
                    player.sendMessage(TextUtil.color("&7Team PvP: " + (!t.pvp ? "&#6BF18DEnabled" : "&cDisabled")));
                } catch (Exception ignored) {}
            }
            default -> player.sendMessage(TextUtil.color("&cUsage: /team <create|invite|join|kick|leave|disband|home|sethome|pvp>"));
        }
        return true;
    }

    private String shortUuid(String uuid) {
        if (uuid == null) return "";
        int dash = uuid.indexOf('-');
        return dash > 0 ? uuid.substring(0, dash) : uuid;
    }
}
