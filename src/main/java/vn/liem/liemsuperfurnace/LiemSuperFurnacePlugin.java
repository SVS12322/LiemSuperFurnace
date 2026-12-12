package vn.liem.liemsuperfurnace;

import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import vn.liem.liemsuperfurnace.command.LsfCommand;
import vn.liem.liemsuperfurnace.config.Settings;
import vn.liem.liemsuperfurnace.furnace.FurnaceManager;
import vn.liem.liemsuperfurnace.listener.FurnaceInventoryListener;
import vn.liem.liemsuperfurnace.listener.FurnaceProtectionListener;
import vn.liem.liemsuperfurnace.listener.FuelDupeGuardListener;
import vn.liem.liemsuperfurnace.listener.SmeltSpeedListener;

/**
 * LiemSuperFurnace — lò nung siêu tốc theo world.
 *
 * <p>Khoi tao: settings -> furnaceManager -> listener -> command.</p>
 *
 * <p>Chi phi moi tick: {@link FurnaceManager} chay {@code runTaskTimer} moi
 * {@code burn-refresh-ticks} tick (mac dinh 20), va chi lap tren tap lo DAng
 * quan ly — khong quet chunk/world. Khong co listener chay moi tick.</p>
 */
public final class LiemSuperFurnacePlugin extends JavaPlugin {

    private Settings settings;
    private FurnaceManager furnaceManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.settings = new Settings(this);
        this.settings.load();

        this.furnaceManager = new FurnaceManager(this);

        getServer().getPluginManager().registerEvents(new SmeltSpeedListener(this), this);
        getServer().getPluginManager().registerEvents(new FurnaceInventoryListener(this), this);
        getServer().getPluginManager().registerEvents(new FurnaceProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new FuelDupeGuardListener(this), this);

        PluginCommand cmd = getCommand("lsf");
        if (cmd != null) {
            LsfCommand executor = new LsfCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        furnaceManager.start();

        getLogger().info("LiemSuperFurnace da bat. Worlds: " + settings.worlds()
                + " | Toc do: " + settings.cookSpeedMultiplier() + "x"
                + " | Nhien lieu vo tan: " + settings.infiniteFuel());
    }

    @Override
    public void onDisable() {
        if (furnaceManager != null) {
            furnaceManager.stop();
        }
        HandlerList.unregisterAll(this);
    }

    /** Reload config + khoi dong lai vong lam moi (xoa tracking cu). */
    public void reloadAll() {
        settings.load();
        furnaceManager.reload();
        getLogger().info("Reload xong. Worlds: " + settings.worlds()
                + " | Toc do: " + settings.cookSpeedMultiplier() + "x");
    }

    public Settings settings() {
        return settings;
    }

    public FurnaceManager furnaceManager() {
        return furnaceManager;
    }
}
