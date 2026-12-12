package vn.liem.liemsuperfurnace.listener;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import vn.liem.liemsuperfurnace.LiemSuperFurnacePlugin;
import vn.liem.liemsuperfurnace.util.Text;

/**
 * Chan moi thao tac lay nhien lieu khoi lo sieu toc.
 *
 * <h2>Bo cuc slot</h2>
 * <pre>
 *   slot 0 = input  -> cho phep
 *   slot 1 = fuel   -> KHOA khi infinite-fuel
 *   slot 2 = result -> cho phep
 * </pre>
 *
 * <h2>Cac duong rut fuel phai chan</h2>
 * <ol>
 *   <li><b>Click truc tiep slot fuel</b> (rawSlot == 1): moi ClickType.</li>
 *   <li><b>COLLECT_TO_CURSOR / DOUBLE_CLICK</b>: Bukkit gom MOI item cung loai
 *       tu toan bo inventory — KE CA slot fuel — vao cursor. Day la lo hong
 *       dupe: double-click o bat ky dau (ke ca tui do) se hut fuel ra.</li>
 *   <li><b>Shift-click</b> slot fuel hoac day item vao fuel.</li>
 *   <li><b>Number key / offhand swap</b> khi dich la fuel.</li>
 *   <li><b>Drag</b> cham slot fuel.</li>
 *   <li><b>Hopper</b> rut fuel.</li>
 * </ol>
 *
 * <h2>Phong thu 2 tang</h2>
 *
 * <p>Ngoai viec chan su kien, {@link #onClickMonitor} chay o MONITOR (sau tat
 * ca listener khac, ke ca khi event bi cancel) de kiem tra lai slot fuel: neu
 * khong con dung item hien thi {amount} -> dat lai. Tang nay vo hieu hoa moi
 * vector rut fuel ma tang 1 bo sot (plugin khac doi thu tu, event la...).</p>
 */
public final class FurnaceInventoryListener implements Listener {

    private static final int INPUT_SLOT = 0;
    private static final int FUEL_SLOT = 1;
    private static final int RESULT_SLOT = 2;

    private final LiemSuperFurnacePlugin plugin;

    public FurnaceInventoryListener(LiemSuperFurnacePlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- open

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!isFurnaceType(event.getInventory().getType())) {
            return;
        }
        Block block = blockOf(event.getView());
        if (block == null || !plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        plugin.furnaceManager().track(block);
        plugin.furnaceManager().applyTo(block);

        // InventoryOpenEvent chay TRUOC khi viewer duoc them -> chay lai 1 tick
        // sau de client nhan duoc packet fuel 64.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (block.getType() == Material.FURNACE
                    || block.getType() == Material.BLAST_FURNACE
                    || block.getType() == Material.SMOKER) {
                plugin.furnaceManager().applyTo(block);
            }
        });
    }

    // ---------------------------------------------------------------- click (chan)

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!isFurnaceType(event.getView().getTopInventory().getType())) {
            return;
        }
        Block block = blockOf(event.getView());
        if (block == null || !plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        if (!fuelLocked() || bypass(event.getWhoClicked())) {
            return;
        }

        int topSize = event.getView().getTopInventory().getSize();
        int raw = event.getRawSlot();
        boolean inTop = raw >= 0 && raw < topSize;
        ClickType click = event.getClick();
        InventoryAction action = event.getAction();

        // 1. Cham dung slot fuel -> chan tuyet doi.
        if (raw == FUEL_SLOT) {
            event.setCancelled(true);
            notifyFuel(event.getWhoClicked());
            return;
        }

        // 2. COLLECT_TO_CURSOR / DOUBLE_CLICK: gom moi item cung loai tu toan bo
        //    inventory (ke ca fuel) vao cursor. Day la lo hong dupe chinh.
        //    Chan bat ke click o top hay bottom.
        if (click == ClickType.DOUBLE_CLICK || action == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            notifyFuel(event.getWhoClicked());
            return;
        }

        // 3. Shift-click / move-to-other: co the day item vao fuel.
        //    - tu input (slot 0) xuong -> chan
        //    - tu tui do (bottom): cho phep NEU item nau duoc (vanilla se dat vao
        //      input), chan NEU chi la nhien lieu (se bi day vao fuel dang khoa).
        if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            if (inTop && raw == INPUT_SLOT) {
                event.setCancelled(true);
                return;
            }
            if (!inTop) {
                ItemStack moving = event.getCurrentItem();
                if (moving != null && plugin.furnaceManager().isSmeltable(moving)) {
                    return; // se vao input, an toan
                }
                event.setCancelled(true);
                return;
            }
        }

        // 4. Number key / offhand swap khi con tro dang o slot fuel da chan o (1).
        //    Nhung neu click o bottom va action HOTBAR_SWAP voi hotbar item la fuel,
        //    co the doi vao fuel -> chan khi item la fuel.
        if ((click == ClickType.NUMBER_KEY || click == ClickType.SWAP_OFFHAND)
                && !inTop) {
            int hotbar = event.getHotbarButton();
            if (hotbar >= 0) {
                ItemStack hotbarItem = event.getWhoClicked().getInventory().getItem(hotbar);
                if (isFuelDisplay(hotbarItem)) {
                    // doi hotbar voi bottom -> khong cham fuel, de nguyen
                }
            }
        }
    }

    // ---------------------------------------------------------------- click (phong thu)

    /**
     * Tang phong thu: chay sau TAT CA listener (MONITOR), ke ca khi event bi
     * cancel. Neu slot fuel khong con dung item hien thi {amount} -> dat lai.
     * Chay tren main thread, chi khi lo sieu toc + infinite-fuel.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onClickMonitor(InventoryClickEvent event) {
        if (!isFurnaceType(event.getView().getTopInventory().getType())) {
            return;
        }
        if (!fuelLocked()) {
            return;
        }
        if (bypass(event.getWhoClicked())) {
            return;
        }
        Block block = blockOf(event.getView());
        if (block == null || !plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        // Chay tick sau de inventory on dinh (cursor/number key xu ly xong)
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (block.getType() == Material.FURNACE
                    || block.getType() == Material.BLAST_FURNACE
                    || block.getType() == Material.SMOKER) {
                plugin.furnaceManager().restoreFuelSlot(block);
                // Thu hoi moi ban sao fuel lot ra tui/cursor (chong dupe)
                if (event.getWhoClicked() instanceof Player p) {
                    plugin.furnaceManager().purgeCarriedFuel(p);
                }
            }
        });
    }

    // ---------------------------------------------------------------- drag

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!isFurnaceType(event.getView().getTopInventory().getType())) {
            return;
        }
        Block block = blockOf(event.getView());
        if (block == null || !plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        if (!fuelLocked() || bypass(event.getWhoClicked())) {
            return;
        }
        for (int raw : event.getRawSlots()) {
            if (raw == FUEL_SLOT) {
                event.setCancelled(true);
                notifyFuel(event.getWhoClicked());
                return;
            }
        }
    }

    // ---------------------------------------------------------------- hopper

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMoveItem(InventoryMoveItemEvent event) {
        if (!plugin.settings().preventFuelHopper()) {
            return;
        }
        Inventory source = event.getSource();
        if (!(source instanceof FurnaceInventory)) {
            return;
        }
        if (event.getDestination() instanceof FurnaceInventory) {
            return;
        }
        Block block = blockOfInventory(source);
        if (block == null || !plugin.furnaceManager().isSuperFurnace(block)) {
            return;
        }
        if (isFuelItem(source, event.getItem())) {
            event.setCancelled(true);
        }
    }

    private boolean isFuelItem(Inventory source, ItemStack item) {
        if (!(source instanceof FurnaceInventory furnaceInv) || item == null) {
            return false;
        }
        ItemStack fuel = furnaceInv.getFuel();
        return fuel != null && fuel.getType() != Material.AIR && fuel.isSimilar(item);
    }

    // ---------------------------------------------------------------- helpers

    private boolean fuelLocked() {
        return plugin.settings().infiniteFuel() && plugin.settings().preventFuelTake();
    }

    private boolean bypass(HumanEntity who) {
        return who instanceof Player p && p.hasPermission("liemsuperfurnace.bypass");
    }

    private boolean isFuelDisplay(ItemStack item) {
        if (item == null) {
            return false;
        }
        Material display = plugin.settings().fuelDisplayItem();
        return display != null && item.getType() == display;
    }

    private static boolean isFurnaceType(InventoryType type) {
        return type == InventoryType.FURNACE
                || type == InventoryType.BLAST_FURNACE
                || type == InventoryType.SMOKER;
    }

    private static Block blockOf(InventoryView view) {
        if (view == null) {
            return null;
        }
        return blockOfInventory(view.getTopInventory());
    }

    private static Block blockOfInventory(Inventory inventory) {
        var holder = inventory.getHolder();
        if (holder instanceof Block block) {
            return block;
        }
        if (holder instanceof org.bukkit.block.Furnace furnace) {
            return furnace.getBlock();
        }
        if (holder instanceof org.bukkit.block.BlockState state) {
            return state.getBlock();
        }
        return null;
    }

    private void notifyFuel(HumanEntity who) {
        if (!(who instanceof Player player)) {
            return;
        }
        String msg = plugin.getConfig().getString("messages.cannot-take-fuel");
        if (msg == null) {
            return;
        }
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        player.sendMessage(Text.color(prefix + msg));
    }
}
