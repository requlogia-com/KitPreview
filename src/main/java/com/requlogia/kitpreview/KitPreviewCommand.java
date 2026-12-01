package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.AdminMenus;
import com.requlogia.kitpreview.menu.MenuView;
import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.provider.KitProviders;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class KitPreviewCommand implements TabExecutor {
    private final KitPreviewPlugin plugin;
    private final PreviewMenus menus;
    private final AdminMenus admin;
    private final KitProviders providers;

    KitPreviewCommand(KitPreviewPlugin plugin, PreviewMenus menus, AdminMenus admin, KitProviders providers) {
        this.plugin = plugin;
        this.menus = menus;
        this.admin = admin;
        this.providers = providers;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reload(sender);
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage(MenuView.colorize(plugin.messages().text("command.player-only")));
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 1 && args[0].equalsIgnoreCase("admin")) {
            if (player.hasPermission("kitpreview.admin")) {
                showNextTick(player, () -> admin.catalog(player, 0));
            } else {
                player.sendMessage(MenuView.colorize(plugin.messages().text("command.admin-denied")));
            }
            return true;
        }
        if (!player.hasPermission("kitpreview.use")) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("command.preview-denied")));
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
        player.sendMessage(MenuView.colorize(plugin.messages().text("command.usage", label, adminHelp)));
        return true;
    }

    private void showNextTick(Player player, Runnable show) {
        // Menu plugins can dispatch player commands inside an inventory click event.
        PlatformScheduler.runEntity(plugin, player, () -> {
            if (player.isOnline()) {
                show.run();
            }
        });
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission("kitpreview.admin")) {
            sender.sendMessage(MenuView.colorize(plugin.messages().text("command.reload-denied")));
            return;
        }
        try {
            plugin.reloadSettings();
            sender.sendMessage(MenuView.colorize(plugin.messages().text("command.reloaded")));
        } catch (Exception exception) {
            plugin.getLogger().log(Level.WARNING, "Could not reload KitPreview settings", exception);
            sender.sendMessage(MenuView.colorize(plugin.messages().text("command.reload-failed")));
        }
    }

    private void open(Player player, String key) {
        if (!player.hasPermission("kitpreview.use")) {
            return;
        }
        List<KitSummary> matches = menus.visibleKits(player).stream()
                .filter(kit -> kit.id().equalsIgnoreCase(key) || (!key.contains(":") && kit.name().equalsIgnoreCase(key)))
                .collect(Collectors.toList());
        if (matches.isEmpty()) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("preview.unavailable")));
        } else if (matches.size() > 1) {
            String ids = matches.stream().map(KitSummary::id).collect(Collectors.joining(", "));
            player.sendMessage(MenuView.colorize(plugin.messages().text("command.ambiguous", ids)));
        } else {
            menus.preview(player, matches.get(0).id(), 0, 0);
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
            return actions.filter(action -> action.startsWith(prefix)).collect(Collectors.toList());
        }
        if (!(sender instanceof Player) || !sender.hasPermission("kitpreview.use")) {
            return Collections.emptyList();
        }
        Player player = (Player) sender;
        if (args.length == 2 && args[0].equalsIgnoreCase("open")) {
            return kitSuggestions(menus.visibleKits(player), args[1], providers.hasMultipleProviders());
        }
        return Collections.emptyList();
    }

    static List<String> kitSuggestions(List<KitSummary> kits, String input, boolean multipleProviders) {
        String prefix = input.toLowerCase(Locale.ROOT);
        boolean qualified = multipleProviders || prefix.contains(":");
        return kits.stream()
                .map(kit -> qualified || kit.name().contains(":") ? kit.id() : kit.name())
                .filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(prefix))
                .collect(Collectors.toList());
    }
}
