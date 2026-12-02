package com.donutcore.rtp;

import com.donutcore.DonutCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class RtpCommand implements CommandExecutor {
    private final DonutCore plugin;
    private final RtpManager rtp;

    public RtpCommand(DonutCore plugin, RtpManager rtp) {
        this.plugin = plugin;
        this.rtp = rtp;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!plugin.getConfigManager().config().getBoolean("COMMANDS.RTP", true)) {
            player.sendMessage(com.donutcore.utils.TextUtil.color("&cThis command is disabled."));
            return true;
        }
        rtp.openMenu(player);
        return true;
    }
}
