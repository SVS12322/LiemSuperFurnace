package vn.liem.liemsuperfurnace.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Doc config.yml thanh cac gia tri typed. Swap atomic khi reload. */
public final class Settings {

    private final JavaPlugin plugin;

    private volatile Set<String> worlds = Set.of();
    private volatile boolean enableFurnace = true;
    private volatile boolean enableBlastFurnace = true;
    private volatile boolean enableSmoker = true;

    private volatile double cookSpeedMultiplier = 20.0;
    private volatile int minimumCookTicks = 2;

    private volatile boolean infiniteFuel = true;
    private volatile Material fuelDisplayItem = Material.BLAZE_ROD;
    private volatile int fuelDisplayAmount = 64;
    private volatile int burnRefreshTicks = 20;
    private volatile int burnDurationTicks = 200;

    private volatile boolean preventBreak = true;
    private volatile boolean preventExplosion = true;
    private volatile boolean preventPiston = true;
    private volatile boolean preventFuelTake = true;
    private volatile boolean preventFuelHopper = true;

    public Settings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        List<String> worldList = cfg.getStringList("worlds");
        Set<String> w = new HashSet<>();
        for (String s : worldList) {
            if (s != null && !s.isBlank()) {
                w.add(s.trim());
            }
        }
        worlds = Set.copyOf(w);

        ConfigurationSection types = cfg.getConfigurationSection("furnace-types");
        if (types != null) {
            enableFurnace = types.getBoolean("FURNACE", true);
            enableBlastFurnace = types.getBoolean("BLAST_FURNACE", true);
            enableSmoker = types.getBoolean("SMOKER", true);
        }

        cookSpeedMultiplier = Math.max(0.1, cfg.getDouble("cook-speed-multiplier", 20.0));
        minimumCookTicks = Math.max(1, cfg.getInt("minimum-cook-ticks", 2));

        infiniteFuel = cfg.getBoolean("infinite-fuel", true);
        fuelDisplayItem = parseMaterial(cfg.getString("fuel-display-item", "BLAZE_ROD"), Material.BLAZE_ROD);
        fuelDisplayAmount = Math.max(1, Math.min(64, cfg.getInt("fuel-display-amount", 64)));
        burnRefreshTicks = Math.max(1, cfg.getInt("burn-refresh-ticks", 20));
        burnDurationTicks = Math.max(burnRefreshTicks + 1, cfg.getInt("burn-duration-ticks", 200));

        ConfigurationSection prot = cfg.getConfigurationSection("protection");
        if (prot != null) {
            preventBreak = prot.getBoolean("prevent-break", true);
            preventExplosion = prot.getBoolean("prevent-explosion", true);
            preventPiston = prot.getBoolean("prevent-piston", true);
            preventFuelTake = prot.getBoolean("prevent-fuel-take", true);
            preventFuelHopper = prot.getBoolean("prevent-fuel-hopper", true);
        }
    }

    private static Material parseMaterial(String raw, Material fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        Material m = Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
        return m == null ? fallback : m;
    }

    // ---------------------------------------------------------------- query

    /** World co nam trong danh sach sieu toc khong. */
    public boolean isActiveWorld(String worldName) {
        return worldName != null && worlds.contains(worldName);
    }

    /** Material co phai lo duoc bat khong (theo config furnace-types). */
    public boolean isEnabledFurnaceType(Material material) {
        return switch (material) {
            case FURNACE -> enableFurnace;
            case BLAST_FURNACE -> enableBlastFurnace;
            case SMOKER -> enableSmoker;
            default -> false;
        };
    }

    /** Vua dung world vua dung loai. */
    public boolean isSuperFurnace(String worldName, Material material) {
        return isActiveWorld(worldName) && isEnabledFurnaceType(material);
    }

    public static boolean isFurnaceBlock(Material material) {
        return material == Material.FURNACE
                || material == Material.BLAST_FURNACE
                || material == Material.SMOKER;
    }

    public Set<String> worlds() {
        return worlds;
    }

    public double cookSpeedMultiplier() {
        return cookSpeedMultiplier;
    }

    public int minimumCookTicks() {
        return minimumCookTicks;
    }

    public boolean infiniteFuel() {
        return infiniteFuel;
    }

    public Material fuelDisplayItem() {
        return fuelDisplayItem;
    }

    public int fuelDisplayAmount() {
        return fuelDisplayAmount;
    }

    public int burnRefreshTicks() {
        return burnRefreshTicks;
    }

    public int burnDurationTicks() {
        return burnDurationTicks;
    }

    public boolean preventBreak() {
        return preventBreak;
    }

    public boolean preventExplosion() {
        return preventExplosion;
    }

    public boolean preventPiston() {
        return preventPiston;
    }

    public boolean preventFuelTake() {
        return preventFuelTake;
    }

    public boolean preventFuelHopper() {
        return preventFuelHopper;
    }
}
