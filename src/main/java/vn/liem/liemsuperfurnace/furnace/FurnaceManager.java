package vn.liem.liemsuperfurnace.furnace;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Furnace;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import vn.liem.liemsuperfurnace.LiemSuperFurnacePlugin;
import vn.liem.liemsuperfurnace.config.Settings;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Trung tam logic lo nung sieu toc.
 *
 * <h2>Vi sao khong quet chunk</h2>
 *
 * <p>Quet toan bo block entity moi tick la cach nhanh nhat de gay lag. Thay vao
 * do, plugin giu mot tap "lo dang quan ly" (theo toa do) — chi them vao khi:
 * <ul>
 *   <li>nguoi choi tuong tac (mo GUI / click slot) trong world active,</li>
 *   <li>lo bat dau nung (FurnaceStartSmeltEvent),</li>
 *   <li>lo duoc dat xuong (BlockPlaceEvent).</li>
 * </ul>
 * Tap nay duoc lam moi burnTime theo nhip {@code burn-refresh-ticks} (mac dinh
 * 1 giay) — chi ghi vao cac lo da biet, khong bao gio quet the gioi.</p>
 *
 * <h2>Vi sao dung cookSpeedMultiplier + setTotalCookTime</h2>
 *
 * <p>Decompile {@code AbstractFurnaceBlockEntity.serverTick} cho thay:
 * <ul>
 *   <li>{@code cookingTotalTime = getTotalCookTime(..., cookSpeedMultiplier)}
 *       duoc goi lai moi khi 1 me hoan thanh va khi bat dau nung.</li>
 *   <li>{@code cookSpeedMultiplier} duoc luu vao NBT ({@code Paper.CookSpeedMultiplier})
 *       nen khong bi reset.</li>
 * </ul>
 * Vi vay {@link Furnace#setCookSpeedMultiplier(double)} la don bền vững;
 * {@code FurnaceStartSmeltEvent#setTotalCookTime} chi de chan can duoi
 * ({@code minimum-cook-ticks}) khi multiplier qua lon.</p>
 *
 * <h2>An toan voi block entity dang mo GUI</h2>
 *
 * <p>{@link Furnace#update()} ghi de toan bo block entity tu snapshot. Neu lo
 * dang co nguoi xem inventory, viec update dinh ky co the lam mat item vua dat
 * vao (snapshot cu ghi de len). Vi vay:</p>
 * <ul>
 *   <li>Khi mo lo ({@code applyTo} tu InventoryOpenEvent): update an toan vi
 *       snapshot vua moi doc.</li>
 *   <li>Trong refresh dinh ky: NEU lo dang co viewer, chi set field tren
 *       snapshot va KHONG update — de vanilla tu giu trang thai. BurnTime van
 *       duoc nap qua FurnaceBurnEvent moi khi me bat dau.</li>
 * </ul>
 */
public final class FurnaceManager {

    private final LiemSuperFurnacePlugin plugin;
    private final JavaPlugin javaPlugin;

    /** Toa do lo dang quan ly: world|xyz. */
    private final Map<String, Boolean> tracked = new ConcurrentHashMap<>();

    /** Key PDC danh dau item nhien lieu hien thi — de thu hoi ban sao lot ra ngoai. */
    private final NamespacedKey fuelTag;

    /** Cache Material da biet nau duoc — tranh tra recipe moi click. */
    private final java.util.Set<Material> smeltableCache =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private BukkitTask refreshTask;

    public FurnaceManager(LiemSuperFurnacePlugin plugin) {
        this.plugin = plugin;
        this.javaPlugin = plugin;
        this.fuelTag = new NamespacedKey(plugin, "fuel_display");
    }

    /** Item nhien lieu hien thi kem PDC tag — khong the nham voi item that. */
    public ItemStack buildFuelDisplay() {
        Material display = plugin.settings().fuelDisplayItem();
        if (display == null || display == Material.AIR) {
            return null;
        }
        int amount = Math.max(1, Math.min(64, plugin.settings().fuelDisplayAmount()));
        ItemStack item = new ItemStack(display, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(fuelTag, PersistentDataType.BYTE, (byte) 1);
            meta.setDisplayName("\u00A7r");
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Item nay co phai nhiên lieu hien thi cua plugin khong (co PDC tag). */
    public boolean isFuelDisplayItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null
                && meta.getPersistentDataContainer().has(fuelTag, PersistentDataType.BYTE);
    }

    /**
     * Khoi phuc slot fuel neu bi lay/ghi de. Chay sau moi click (tang phong thu).
     * Chi tac dong lo sieu toc + infinite-fuel + lo dang mo.
     */
    public void restoreFuelSlot(Block block) {
        Settings s = plugin.settings();
        if (!s.infiniteFuel()) {
            return;
        }
        if (!(block.getState() instanceof Furnace furnace)) {
            return;
        }
        try {
            FurnaceInventory inv = furnace.getInventory();
            ItemStack fuel = inv.getFuel();
            ItemStack want = buildFuelDisplay();
            if (want == null) {
                return;
            }
            if (fuel != null && fuel.getType() != Material.AIR) {
                if (isFuelDisplayItem(fuel) && fuel.getAmount() == want.getAmount()) {
                    return; // dung roi
                }
                if (!isFuelDisplayItem(fuel)) {
                    return; // item that (admin bypass) -> khong dung vao
                }
            }
            inv.setFuel(want);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Thu hoi moi item nhien lieu hien thi nam ngoai lo (trong tui nguoi choi).
     * Goi dinh ky hoac sau click — chong dupe triet de.
     */
    public void purgeCarriedFuel(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (isFuelDisplayItem(it)) {
                inv.setItem(i, null);
            }
        }
        ItemStack cursor = player.getItemOnCursor();
        if (isFuelDisplayItem(cursor)) {
            player.setItemOnCursor(null);
        }
    }

    /** Item nay co the nau duoc (co cooking recipe) khong. */
    public boolean isSmeltable(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        Material type = item.getType();
        if (smeltableCache.contains(type)) {
            return true;
        }
        // chua co trong cache: tra cuu thuc te (ItemStack de ho tro recipe theo meta)
        boolean found = false;
        for (org.bukkit.inventory.Recipe r : plugin.getServer().getRecipesFor(item)) {
            if (r instanceof org.bukkit.inventory.CookingRecipe<?>) {
                found = true;
                break;
            }
        }
        if (found && smeltableCache.size() < 512) {
            smeltableCache.add(type);
        }
        return found;
    }

    public void purgeViewers(Block block) {
        if (!(block.getState() instanceof Furnace furnace)) {
            return;
        }
        for (HumanEntity viewer : furnace.getInventory().getViewers()) {
            if (viewer instanceof Player p) {
                purgeCarriedFuel(p);
            }
        }
    }

    // ---------------------------------------------------------------- lifecycle

    public void start() {
        stop();
        Settings s = plugin.settings();
        refreshTask = plugin.getServer().getScheduler().runTaskTimer(
                javaPlugin, this::refreshTracked, s.burnRefreshTicks(), s.burnRefreshTicks());
    }

    public void stop() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        tracked.clear();
    }

    public void reload() {
        tracked.clear();
        start();
    }

    // ---------------------------------------------------------------- tracking

    private static String key(Block block) {
        return key(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    private static String key(Location loc) {
        return key(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    private static String key(String world, int x, int y, int z) {
        return world + "|" + x + "|" + y + "|" + z;
    }

    public void track(Block block) {
        if (!plugin.settings().isSuperFurnace(block.getWorld().getName(), block.getType())) {
            return;
        }
        tracked.putIfAbsent(key(block), Boolean.TRUE);
    }

    public void untrack(Block block) {
        tracked.remove(key(block));
    }

    public boolean isTracked(Block block) {
        return tracked.containsKey(key(block));
    }

    public boolean isSuperFurnace(Block block) {
        return plugin.settings().isSuperFurnace(block.getWorld().getName(), block.getType());
    }

    // ---------------------------------------------------------------- apply

    /**
     * Ap cau hinh len lo. CHI goi khi snapshot moi (mo lo, dat lo, bat dau nung).
     *
     * <p>Thu tu quan trong: {@code update()} phai chay TRUOC khi dat fuel hien thi.
     * Ly do: {@code block.getState()} la snapshot, nhung {@code furnace.getInventory()}
     * tra ve LIVE inventory (khi block da placed). Neu dat fuel truoc roi update(),
     * snapshot cu se ghi de len live va xoa mat fuel vua dat.</p>
     */
    public void applyTo(Block block) {
        if (!(block.getState() instanceof Furnace furnace)) {
            return;
        }
        Settings s = plugin.settings();
        try {
            furnace.setCookSpeedMultiplier(s.cookSpeedMultiplier());
            if (s.infiniteFuel()) {
                furnace.setBurnTime((short) s.burnDurationTicks());
            }
            // 1. Day snapshot xuong live truoc
            furnace.update(true, false);
            // 2. Roi moi dat fuel hien thi vao live inventory — khong bi ghi de
            if (s.infiniteFuel()) {
                ensureFuelDisplay(furnace);
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("Khong ap duoc cau hinh len lo tai "
                    + block.getLocation() + ": " + t.getMessage());
        }
    }

    /**
     * Duy trì item hien thi o slot fuel: dung loai + dung so luong.
     *
     * <p>Chay moi lan refresh va moi lan mo lo. Ghi de khi:
     * <ul>
     *   <li>slot trong,</li>
     *   <li>khac loai item,</li>
     *   <li>dung loai nhung sai so luong (vd. vanilla da tieu hao bot 1 cai).</li>
     * </ul>
     * Nho vay mem luon thay dung {@code amount} (mac dinh 64) du vanilla co
     * tru 1 don vi fuel khi bat dau chay.</p>
     */
    private void ensureFuelDisplay(Furnace furnace) {
        ItemStack want = buildFuelDisplay();
        if (want == null) {
            return;
        }
        FurnaceInventory inv = furnace.getInventory();
        ItemStack fuel = inv.getFuel();
        if (fuel != null && isFuelDisplayItem(fuel) && fuel.getAmount() == want.getAmount()) {
            return; // da dung, khong dung vao
        }
        inv.setFuel(want);
    }

    // ---------------------------------------------------------------- refresh

    /**
     * Chay moi {@code burn-refresh-ticks}. Chi cham lo da biet.
     *
     * <p>Neu lo dang co nguoi xem inventory, KHONG update() de tranh ghi de
     * snapshot cu len item vua dat. Van co gang giu lua chay bang cach set
     * burnTime tren block state hien tai (doc lai moi lan trong vong lap).</p>
     */
    private void refreshTracked() {
        if (tracked.isEmpty()) {
            return;
        }
        Settings s = plugin.settings();
        var it = tracked.keySet().iterator();
        while (it.hasNext()) {
            String k = it.next();
            Resolved r = resolve(k);
            switch (r.status) {
                case ORPHAN -> it.remove();
                case UNLOADED -> {
                    continue;
                }
                case OK -> { }
            }
            Block block = r.block;
            if (!s.isSuperFurnace(block.getWorld().getName(), block.getType())) {
                it.remove();
                continue;
            }
            if (!(block.getState() instanceof Furnace furnace)) {
                it.remove();
                continue;
            }
            try {
                boolean open = !furnace.getInventory().getViewers().isEmpty();
                if (s.infiniteFuel()) {
                    furnace.setBurnTime((short) s.burnDurationTicks());
                }
                // Day snapshot xuong live TRUOC (chi khi lo dong), roi moi dat fuel.
                // Neu lo dang mo thi khong update() — setFuel ghi thang live inventory.
                if (!open) {
                    furnace.update(true, false);
                }
                if (s.infiniteFuel()) {
                    ensureFuelDisplay(furnace);
                }
            } catch (Throwable t) {
                it.remove();
            }
        }
    }

    private enum Status {
        OK,
        UNLOADED,
        ORPHAN
    }

    private record Resolved(Status status, Block block) {
        static final Resolved ORPHAN = new Resolved(Status.ORPHAN, null);
        static final Resolved UNLOADED = new Resolved(Status.UNLOADED, null);
    }

    private Resolved resolve(String key) {
        String[] parts = key.split("\\|");
        if (parts.length != 4) {
            return Resolved.ORPHAN;
        }
        World world = plugin.getServer().getWorld(parts[0]);
        if (world == null) {
            return Resolved.ORPHAN;
        }
        try {
            int x = Integer.parseInt(parts[1]);
            int y = Integer.parseInt(parts[2]);
            int z = Integer.parseInt(parts[3]);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                return Resolved.UNLOADED;
            }
            return new Resolved(Status.OK, world.getBlockAt(x, y, z));
        } catch (NumberFormatException e) {
            return Resolved.ORPHAN;
        }
    }

    public int trackedCount() {
        return tracked.size();
    }
}
