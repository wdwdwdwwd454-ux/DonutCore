package com.donutcore.tools;

import com.donutcore.DonutCore;
import com.donutcore.utils.SoundUtil;
import com.donutcore.utils.TextUtil;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AmethystToolListener implements Listener {
    private final DonutCore plugin;
    private final AmethystToolsManager tools;

    public AmethystToolListener(DonutCore plugin, AmethystToolsManager tools) {
        this.plugin = plugin;
        this.tools = tools;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE) return;
        ItemStack tool = player.getInventory().getItemInMainHand();
        String type = tools.getToolType(tool);
        if (type == null) return;
        if (tools.isExpired(tool)) {
            event.setCancelled(true);
            player.sendMessage(TextUtil.color("&cYour tool has expired."));
            return;
        }
        Block origin = event.getBlock();
        String base = baseOf(type);

        boolean handled = switch (base) {
            case "drill" -> { breakDrill(player, tool, origin); yield true; }
            case "shovel" -> { breakArea(player, tool, origin, 1); yield true; }
            case "tree-chopper" -> { chopTree(player, tool, origin); yield true; }
            case "sellaxe" -> { sellChest(player, tool, origin); event.setCancelled(true); yield true; }
            default -> false;
        };
        if (!handled) return;
        playAmethystBreak(player);
        if (!tools.consumeUse(player, tool)) {
            player.sendMessage(TextUtil.color("&cYour tool has expired."));
            player.getInventory().setItemInMainHand(null);
            SoundUtil.play(plugin, player, "DRILL.ITEM-BREAK");
        }
    }

    private void breakDrill(Player player, ItemStack tool, Block origin) {
        Material toolMat = tool.getType();
        BlockFace face = getTargetFace(player, origin);
        Set<String> seen = new HashSet<>();
        List<Block> targets = new ArrayList<>();
        for (int forward = 0; forward < 1; forward++) {
            Block center = origin.getRelative(face, forward);
            collectPlane3x3(center, face, targets, seen);
        }
        for (Block b : targets) {
            if (b.equals(origin)) continue;
            if (b.getType().isAir() || isUnbreakable(b.getType())) continue;
            if (!isToolValidFor(toolMat, b.getType())) continue;
            b.breakNaturally(tool);
        }
    }

    private void collectPlane3x3(Block center, BlockFace face, List<Block> out, Set<String> seen) {
        Vector n = face.getDirection().normalize();
        Vector a;
        if (Math.abs(n.getY()) > 0.9) a = new Vector(1, 0, 0);
        else a = new Vector(0, 1, 0);
        Vector b = n.clone().crossProduct(a).normalize();
        a = b.clone().crossProduct(n).normalize();
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Block block = center.getLocation().add(a.clone().multiply(i)).add(b.clone().multiply(j)).getBlock();
                String key = block.getWorld().getName() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
                if (seen.add(key)) out.add(block);
            }
        }
    }

    private BlockFace getTargetFace(Player player, Block block) {
        try {
            var r = player.rayTraceBlocks(6.0);
            if (r != null && r.getHitBlockFace() != null) return r.getHitBlockFace().getOppositeFace();
        } catch (Throwable ignored) {}
        Vector dir = player.getLocation().getDirection();
        if (Math.abs(dir.getY()) > Math.abs(dir.getX()) && Math.abs(dir.getY()) > Math.abs(dir.getZ())) {
            return dir.getY() > 0 ? BlockFace.UP : BlockFace.DOWN;
        }
        return player.getFacing();
    }

    private void breakArea(Player player, ItemStack tool, Block origin, int radius) {
        Material toolMat = tool.getType();
        List<Block> targets = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    Block b = origin.getRelative(x, y, z);
                    if (b.getType().isAir() || isUnbreakable(b.getType())) continue;
                    if (!isToolValidFor(toolMat, b.getType())) continue;
                    targets.add(b);
                }
            }
        }
        for (Block b : targets) {
            if (!b.getType().isAir()) b.breakNaturally(tool);
        }
    }

    private boolean isUnbreakable(Material m) {
        return switch (m) {
            case BEDROCK, END_PORTAL, END_PORTAL_FRAME, END_GATEWAY, NETHER_PORTAL,
                 BARRIER, LIGHT, STRUCTURE_VOID, STRUCTURE_BLOCK, JIGSAW, COMMAND_BLOCK,
                 CHAIN_COMMAND_BLOCK, REPEATING_COMMAND_BLOCK, SPAWNER, REINFORCED_DEEPSLATE -> true;
            default -> false;
        };
    }

    private boolean isToolValidFor(Material tool, Material block) {
        String tb = tool.name();
        String bb = block.name();
        if (tb.endsWith("PICKAXE")) {
            return bb.contains("STONE") || bb.contains("ORE") || bb.contains("COBBLESTONE")
                    || bb.contains("DEEPSLATE") || bb.contains("NETHERRACK") || bb.contains("ANDESITE")
                    || bb.contains("DIORITE") || bb.contains("GRANITE") || bb.contains("TUFF")
                    || bb.contains("CALCITE") || bb.contains("BASALT") || bb.contains("BLACKSTONE");
        }
        if (tb.endsWith("SHOVEL")) {
            return bb.contains("DIRT") || bb.contains("SAND") || bb.contains("GRAVEL")
                    || bb.contains("CLAY") || bb.contains("SNOW") || bb.contains("MUD")
                    || bb.contains("SOUL_SAND") || bb.contains("COARSE_DIRT") || bb.contains("ROOTED_DIRT");
        }
        return false;
    }

    private void chopTree(Player player, ItemStack tool, Block origin) {
        if (!isLog(origin.getType()) && !isLeaves(origin.getType())) return;
        List<Block> connected = new ArrayList<>();
        collectTree(origin, connected, new HashSet<>());
        for (Block b : connected) {
            if (b.equals(origin)) continue;
            if (!b.getType().isAir()) b.breakNaturally(tool);
        }
    }

    private void collectTree(Block start, List<Block> out, Set<String> visited) {
        java.util.ArrayDeque<Block> queue = new java.util.ArrayDeque<>();
        queue.add(start);
        int limit = 512;
        while (!queue.isEmpty() && out.size() < limit) {
            Block b = queue.poll();
            String key = b.getWorld().getName() + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ();
            if (!visited.add(key)) continue;
            if (!isLog(b.getType()) && !isLeaves(b.getType())) continue;
            out.add(b);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        queue.add(b.getRelative(dx, dy, dz));
                    }
                }
            }
        }
    }

    private boolean isLog(Material m) {
        String n = m.name();
        return n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") || n.endsWith("_HYPHAE") || n.endsWith("_HYPHA");
    }

    private boolean isLeaves(Material m) {
        String n = m.name();
        return n.endsWith("_LEAVES") || n.equals("MANGROVE_ROOTS") || n.equals("NETHER_WART_BLOCK") || n.equals("WARPED_WART_BLOCK");
    }

    private void sellChest(Player player, ItemStack tool, Block block) {
        if (!(block.getState() instanceof org.bukkit.inventory.InventoryHolder holder)) {
            return;
        }
        plugin.getEconomyManager().ensureProfile(player);
        org.bukkit.inventory.Inventory inv = holder.getInventory();
        double total = 0;
        int count = 0;
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || it.getType().isAir()) continue;
            double worth = plugin.getEconomyManager().worthOf(it.getType());
            if (worth <= 0) continue;
            total += worth * it.getAmount();
            count += it.getAmount();
            inv.setItem(i, null);
        }
        if (count <= 0 || total <= 0) {
            player.sendMessage(TextUtil.color("&cNo sellable items found."));
            return;
        }
        plugin.getEconomyManager().addBalance(player.getUniqueId(), total);
        String msg = plugin.getConfigManager().config().getString("SETTINGS.SELL-MESSAGE", "&#6BF18D+%amount%");
        player.sendMessage(TextUtil.apply(msg, java.util.Map.of("amount", plugin.getEconomyManager().format(total), "price", plugin.getEconomyManager().format(total))));
        SoundUtil.play(plugin, player, "SELL.SOUND");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null) return;
        String type = tools.getToolType(item);
        if (type == null) return;
        if (tools.isExpired(item)) {
            event.setCancelled(true);
            player.sendMessage(TextUtil.color("&cYour tool has expired."));
            return;
        }
        String base = baseOf(type);

        if (base.endsWith("-drain-bucket")) {
            if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
                event.setCancelled(true);
                drainLiquid(player, item, event.getClickedBlock(), base);
                playAmethystBreak(player);
            }
            return;
        }
        if (base.endsWith("-bucket")) {
            if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                if (!tools.consumeUse(player, item)) {
                    player.sendMessage(TextUtil.color("&cYour tool has expired."));
                    player.getInventory().setItemInMainHand(null);
                } else playAmethystBreak(player);
            }
            return;
        }
        if (base.equals("rocket")) {
            if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);
                Vector dir = player.getLocation().getDirection().normalize();
                double boost = plugin.getConfigManager().amethystTools().getDouble("tools." + type + ".boost", 2.0);
                Vector vel = player.getVelocity().add(dir.multiply(1.2 * boost));
                vel.setY(Math.max(vel.getY(), 0.42 * boost));
                player.setVelocity(vel);
                playAmethystBreak(player);
                if (!tools.consumeUse(player, item)) {
                    player.sendMessage(TextUtil.color("&cYour tool has expired."));
                    player.getInventory().setItemInMainHand(null);
                }
            }
            return;
        }
        if (base.equals("jump-feather")) {
            if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);
                player.setVelocity(player.getVelocity().setY(1.2));
                playAmethystBreak(player);
                if (!tools.consumeUse(player, item)) {
                    player.sendMessage(TextUtil.color("&cYour tool has expired."));
                    player.getInventory().setItemInMainHand(null);
                }
            }
            return;
        }
        if (base.equals("nether-hoe")) {
            if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
                event.setCancelled(true);
                tillArea(player, item, event.getClickedBlock());
                playAmethystBreak(player);
            }
        }
    }

    private void drainLiquid(Player player, ItemStack item, Block center, String base) {
        Material target = base.startsWith("lava") ? Material.LAVA : Material.WATER;
        boolean anyFluid = base.startsWith("fluid");
        int drained = 0;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Block b = center.getRelative(x, 0, z);
                if (b.getType() == target || (anyFluid && (b.getType() == Material.WATER || b.getType() == Material.LAVA))) {
                    b.setType(Material.AIR);
                    drained++;
                }
            }
        }
        if (drained > 0 && !tools.consumeUse(player, item)) {
            player.sendMessage(TextUtil.color("&cYour tool has expired."));
            player.getInventory().setItemInMainHand(null);
        }
    }

    private void tillArea(Player player, ItemStack tool, Block center) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Block b = center.getRelative(x, 0, z);
                if (b.getType() == Material.GRASS_BLOCK || b.getType() == Material.DIRT) {
                    b.setType(Material.FARMLAND);
                }
            }
        }
        if (!tools.consumeUse(player, tool)) {
            player.sendMessage(TextUtil.color("&cYour tool has expired."));
            player.getInventory().setItemInMainHand(null);
        }
    }

    private void playAmethystBreak(Player player) {
        SoundUtil.play(plugin, player, "AMETHYST.BREAK");
    }

    private String baseOf(String type) {
        if (type == null) return "";
        return type.replace("-timebased", "");
    }
}