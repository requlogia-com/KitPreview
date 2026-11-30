package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.AdminMenus;
import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.stream.Stream;

final class KitPreviewCommand implements TabExecutor {
    private final KitPreviewPlugin plugin;
    private final PreviewMenus menus;
    private final AdminMenus admin;

    KitPreviewCommand(KitPreviewPlugin plugin, PreviewMenus menus, AdminMenus admin) {
        this.plugin = plugin;
        this.menus = menus;
        this.admin = admin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reload(sender);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.messages().text("command.player-only"));
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("admin")) {
            if (player.hasPermission("kitpreview.admin")) {
                showNextTick(player, () -> admin.catalog(player, 0));
            } else {
                player.sendMessage(plugin.messages().text("command.admin-denied"));
            }
            return true;
        }
        if (!player.hasPermission("kitpreview.use")) {
            player.sendMessage(plugin.messages().text("command.preview-denied"));
            return true;
        }
        if (args.length == 0) {
            showNextTick(player, () -> menus.catalog(player, 0));
            return true;
        }
        if (args.length > 1 && args[0].equalsIgnoreCase("open")) {
            String key = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            showNextTick(player, () -> open(player, key));
            return true;
        }
        String adminHelp = player.hasPermission("kitpreview.admin") ? " | admin | reload" : "";
        player.sendMessage(plugin.messages().text("command.usage", label, adminHelp));
        return true;
    }

    private void showNextTick(Player player, Runnable show) {
        // Menu plugins can dispatch player commands inside an inventory click event.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                show.run();
            }
        });
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission("kitpreview.admin")) {
            sender.sendMessage(plugin.messages().text("command.reload-denied"));
            return;
        }
        try {
            plugin.reloadSettings();
            sender.sendMessage(plugin.messages().text("command.reloaded"));
        } catch (Exception exception) {
            plugin.getLogger().log(Level.WARNING, "Could not reload KitPreview settings", exception);
            sender.sendMessage(plugin.messages().text("command.reload-failed"));
        }
    }

    private void open(Player player, String key) {
        if (!player.hasPermission("kitpreview.use")) {
            return;
        }
        var matches = menus.visibleKits(player).stream().filter(kit -> kit.id().equalsIgnoreCase(key)
                || (!key.contains(":") && kit.name().equalsIgnoreCase(key))).toList();
        if (matches.isEmpty()) {
            player.sendMessage(plugin.messages().text("preview.unavailable"));
        } else if (matches.size() > 1) {
            player.sendMessage(plugin.messages().text("command.ambiguous", String.join(", ", matches.stream().map(KitSummary::id).toList())));
        } else {
            menus.preview(player, matches.getFirst().id(), 0, 0);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            Stream<String> actions = sender.hasPermission("kitpreview.admin") ? Stream.of("admin", "reload") : Stream.empty();
            if (sender instanceof Player && sender.hasPermission("kitpreview.use")) {
                actions = Stream.concat(Stream.of("open"), actions);
            }
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return actions.filter(action -> action.startsWith(prefix)).toList();
        }
        if (!(sender instanceof Player player) || !player.hasPermission("kitpreview.use")) {
            return List.of();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("open")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return menus.visibleKits(player).stream().map(KitSummary::id)
                    .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return List.of();
    }
}
