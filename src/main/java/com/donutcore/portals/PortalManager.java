package com.donutcore.portals;

import com.donutcore.DonutCore;
import com.donutcore.utils.LocationUtil;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

public final class PortalManager implements Listener {
    public static final class Cuboid {
        public final String world; public final int x1,y1,z1,x2,y2,z2;
        public Cuboid(String world,int x1,int y1,int z1,int x2,int y2,int z2){
            this.world=world;this.x1=Math.min(x1,x2);this.y1=Math.min(y1,y2);this.z1=Math.min(z1,z2);
            this.x2=Math.max(x1,x2);this.y2=Math.max(y1,y2);this.z2=Math.max(z1,z2);
        }
        public boolean contains(Location l){
            if(l==null||l.getWorld()==null||!l.getWorld().getName().equalsIgnoreCase(world)) return false;
            int x=l.getBlockX(),y=l.getBlockY(),z=l.getBlockZ();
            return x>=x1&&x<=x2&&y>=y1&&y<=y2&&z>=z1&&z<=z2;
        }
    }
    private final DonutCore plugin;
    private final Map<String, Cuboid> portalRegions = new HashMap<>();
    private final Map<String, String> portalDestinations = new HashMap<>();

    public PortalManager(DonutCore plugin){ this.plugin=plugin; reload(); }

    public final void reload() {
        portalRegions.clear(); portalDestinations.clear();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement("SELECT name,pos1,pos2,destination FROM portals");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String name = rs.getString("name");
                Cuboid c = toCuboid(rs.getString("pos1"), rs.getString("pos2"));
                if (c != null) {
                    portalRegions.put(name.toLowerCase(), c);
                    portalDestinations.put(name.toLowerCase(), rs.getString("destination"));
                }
            }
        } catch (Exception ignored) {}
    }

    private Cuboid toCuboid(String p1s, String p2s){
        Location a = LocationUtil.deserializeBlock(p1s), b = LocationUtil.deserializeBlock(p2s);
        if (a==null||b==null||a.getWorld()==null||b.getWorld()==null||!a.getWorld().equals(b.getWorld())) return null;
        return new Cuboid(a.getWorld().getName(), a.getBlockX(),a.getBlockY(),a.getBlockZ(), b.getBlockX(),b.getBlockY(),b.getBlockZ());
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e){
        if (e.getFrom().getBlockX()==e.getTo().getBlockX() && e.getFrom().getBlockY()==e.getTo().getBlockY() && e.getFrom().getBlockZ()==e.getTo().getBlockZ()) return;
        Player p = e.getPlayer();
        for (Map.Entry<String,Cuboid> en : portalRegions.entrySet()) {
            if (en.getValue().contains(p.getLocation())) {
                String dest = portalDestinations.get(en.getKey());
                Location loc = LocationUtil.deserialize(dest);
                if (loc != null && loc.getWorld() != null) {
                    if (plugin.getTeleportUtil() != null) plugin.getTeleportUtil().teleport(p, loc, "WARP");
                    else p.teleport(loc);
                }
                return;
            }
        }
    }
}
