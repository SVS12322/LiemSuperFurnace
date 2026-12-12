package vn.liem.liemsuperfurnace.listener;

import org.bukkit.block.Block;
import org.bukkit.block.Furnace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;
import vn.liem.liemsuperfurnace.LiemSuperFurnacePlugin;

/**
 * Tang toc do nung va giu nhien lieu vo tan.
 *
 * <h2>FurnaceStartSmeltEvent</h2>
 *
 * <p>Vanilla goi event nay khi bat dau 1 me, voi {@code totalCookTime} da tinh
 * theo {@code cookSpeedMultiplier}. Ta chi chan can duoi: neu
 * {@code totalCookTime < minimum-cook-ticks} thi nang len — de tranh multiplier
 * qua lon lam cookTimeTotal = 0 (co the gay nung tuc thi lien tuc, kho kiem soat
 * va co the lag khi nhieu lo cung luc).</p>
 *
 * <p>Dong thoi dam bao {@code cookSpeedMultiplier} dung config hien tai (phong
 * khi lo duoc dat tu truoc khi reload config).</p>
 *
 * <h2>FurnaceBurnEvent</h2>
 *
 * <p>Khi bat nhien lieu vo tan: {@code setConsumeFuel(false)} de khong tieu hao
 * item fuel, {@code setBurnTime(duration)} de lua chay lau, va {@code setBurning(true)}.
 * Nhung {@code setConsumeFuel} chi co tac dung khi co fuel that trong slot —
 * nen {@code FurnaceManager} cung cap display item + refresh burnTime dinh ky.</p>
 */
public final class SmeltSpeedListener implements Listener {

    private final LiemSuperFurnacePlugin plugin;

    public SmeltSpeedListener(LiemSuperFurnacePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStartSmelt(FurnaceStartSmeltEvent event) {
        Block block = event.getBlock();
        if (!plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        plugin.furnaceManager().track(block);

        // dam bao multiplier dung config
        if (block.getState() instanceof Furnace furnace) {
            try {
                furnace.setCookSpeedMultiplier(plugin.settings().cookSpeedMultiplier());
            } catch (Throwable ignored) {
            }
        }

        // chan can duoi
        int min = plugin.settings().minimumCookTicks();
        if (event.getTotalCookTime() < min) {
            event.setTotalCookTime(min);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(FurnaceBurnEvent event) {
        Block block = event.getBlock();
        if (!plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        plugin.furnaceManager().track(block);
        if (!plugin.settings().infiniteFuel()) {
            return;
        }
        // Khong tieu hao fuel + giu lua chay
        event.setConsumeFuel(false);
        event.setBurnTime(plugin.settings().burnDurationTicks());
        event.setBurning(true);
    }
}
