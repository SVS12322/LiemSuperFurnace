package vn.liem.liemsuperfurnace.listener;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import vn.liem.liemsuperfurnace.LiemSuperFurnacePlugin;
import vn.liem.liemsuperfurnace.config.Settings;
import vn.liem.liemsuperfurnace.util.Text;

/**
 * Bao ve block lo nung trong world sieu toc: khong dap, khong no, khong piston.
 */
public final class FurnaceProtectionListener implements Listener {

    private final LiemSuperFurnacePlugin plugin;

    public FurnaceProtectionListener(LiemSuperFurnacePlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- place

    /** Khi dat lo sieu toc: bat dau tracking + ap cau hinh. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlock();
        if (!Settings.isFurnaceBlock(block.getType())) {
            return;
        }
        if (!plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        // tick sau: block entity da san sang
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (block.getType() == event.getBlock().getType()) {
                plugin.furnaceManager().track(block);
            }
        });
    }

    // ---------------------------------------------------------------- break

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!plugin.settings().preventBreak()) {
            return;
        }
        Block block = event.getBlock();
        if (!Settings.isFurnaceBlock(block.getType())) {
            return;
        }
        if (!plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        Player player = event.getPlayer();
        if (player.hasPermission("liemsuperfurnace.bypass")) {
            // cho phep dap: go tracking de khong lam moi block da mat
            plugin.furnaceManager().untrack(block);
            return;
        }
        event.setCancelled(true);
        String msg = plugin.getConfig().getString("messages.cannot-break");
        if (msg != null) {
            player.sendMessage(Text.color(
                    plugin.getConfig().getString("messages.prefix", "") + msg));
        }
    }

    // ---------------------------------------------------------------- explosion

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!plugin.settings().preventExplosion()) {
            return;
        }
        event.blockList().removeIf(this::isProtectedFurnace);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!plugin.settings().preventExplosion()) {
            return;
        }
        event.blockList().removeIf(this::isProtectedFurnace);
    }

    // ---------------------------------------------------------------- piston

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!plugin.settings().preventPiston()) {
            return;
        }
        for (Block moved : event.getBlocks()) {
            // Block bi day di, va block dich (moved + direction)
            if (isProtectedFurnace(moved)
                    || isProtectedFurnace(moved.getRelative(event.getDirection()))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!plugin.settings().preventPiston()) {
            return;
        }
        for (Block moved : event.getBlocks()) {
            if (isProtectedFurnace(moved)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- helper

    private boolean isProtectedFurnace(Block block) {
        return Settings.isFurnaceBlock(block.getType())
                && plugin.furnaceManager().isSuperFurnace(block);
    }
}
