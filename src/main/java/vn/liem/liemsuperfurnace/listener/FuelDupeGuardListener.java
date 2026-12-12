package vn.liem.liemsuperfurnace.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import vn.liem.liemsuperfurnace.LiemSuperFurnacePlugin;

/**
 * Tang phong thu toan cuc chong dupe nhien lieu.
 *
 * <h2>Van de</h2>
 *
 * <p>Listener o lo chi chan khi nguoi choi dang thao tac trong GUI lo. Nhung
 * neu item hien thi bi rut ra bang mot duong nao do (lo hong event, plugin khac
 * chay sau, hoac doi/thao tac ngoai lo), item co PDC tag se nam trong tui nguoi
 * choi va co the dung lam nhien lieu that / nhan ban.</p>
 *
 * <h2>Giai phap</h2>
 *
 * <p>Item nhien lieu hien thi mang PDC {@code fuel_display}. Bat ky luc nao item
 * do nam ngoai lo (trong tui, tren cursor) deu la bat thuong -> thu hoi. Quet
 * o cac moc: click bat ky inventory, drag, drop, doi slot, nhat item, dong lo,
 * doi item tren tay. Chi phi thap (chi quet khi co thao tac, khong quet moi tick).</p>
 */
public final class FuelDupeGuardListener implements Listener {

    private final LiemSuperFurnacePlugin plugin;

    public FuelDupeGuardListener(LiemSuperFurnacePlugin plugin) {
        this.plugin = plugin;
    }

    private void sweep(Player player) {
        if (player == null) {
            return;
        }
        plugin.furnaceManager().purgeCarriedFuel(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            plugin.getServer().getScheduler().runTask(plugin, () -> sweep(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            plugin.getServer().getScheduler().runTask(plugin, () -> sweep(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            plugin.getServer().getScheduler().runTask(plugin, () -> sweep(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onDrop(PlayerDropItemEvent event) {
        if (plugin.furnaceManager().isFuelDisplayItem(event.getItemDrop().getItemStack())) {
            event.getItemDrop().remove();
        }
        sweep(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (plugin.furnaceManager().isFuelDisplayItem(event.getMainHandItem())
                || plugin.furnaceManager().isFuelDisplayItem(event.getOffHandItem())) {
            event.setCancelled(true);
        }
        sweep(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onHeld(PlayerItemHeldEvent event) {
        sweep(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onPickup(PlayerPickupItemEvent event) {
        if (plugin.furnaceManager().isFuelDisplayItem(event.getItem().getItemStack())) {
            event.setCancelled(true);
            event.getItem().remove();
            return;
        }
        sweep(event.getPlayer());
    }
}
