package vn.liem.liemsuperfurnace.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import vn.liem.liemsuperfurnace.LiemSuperFurnacePlugin;
import vn.liem.liemsuperfurnace.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /lsf reload | info */
public final class LsfCommand implements CommandExecutor, TabCompleter {

    private final LiemSuperFurnacePlugin plugin;

    public LsfCommand(LiemSuperFurnacePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("liemsuperfurnace.admin")) {
            sender.sendMessage(Text.color(prefix() + msg("no-permission")));
            return true;
        }
        if (args.length == 0) {
            usage(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadAll();
                String text = msg("reloaded")
                        .replace("%worlds%", String.join(", ", plugin.settings().worlds()))
                        .replace("%speed%", String.valueOf(plugin.settings().cookSpeedMultiplier()));
                sender.sendMessage(Text.color(prefix() + text));
            }
            case "info" -> info(sender);
            default -> usage(sender);
        }
        return true;
    }

    private void info(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Text.color("&7Worlds: " + String.join(", ", plugin.settings().worlds())));
            return;
        }
        String world = player.getWorld().getName();
        boolean active = plugin.settings().isActiveWorld(world);
        String text = (active ? msg("world-active") : msg("world-inactive"))
                .replace("%world%", world);
        player.sendMessage(Text.color(prefix() + text));
        player.sendMessage(Text.color("&7Tốc độ: &e" + plugin.settings().cookSpeedMultiplier() + "x"
                + " &8| &7Nhiên liệu vô tận: &e" + plugin.settings().infiniteFuel()
                + " &8| &7Lò đang quản lý: &e" + plugin.furnaceManager().trackedCount()));
    }

    private void usage(CommandSender sender) {
        sender.sendMessage(Text.color(prefix() + msg("usage")));
        sender.sendMessage(Text.color(" &e/lsf info &7- kiểm tra world hiện tại"));
    }

    private String prefix() {
        return plugin.getConfig().getString("messages.prefix", "");
    }

    private String msg(String key) {
        String v = plugin.getConfig().getString("messages." + key);
        return v == null ? "" : v;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("reload", "info")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        }
        return out;
    }
}
