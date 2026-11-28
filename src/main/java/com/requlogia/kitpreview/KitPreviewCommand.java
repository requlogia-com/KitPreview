package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class KitPreviewCommand implements TabExecutor {
    private final PreviewMenus menus;

    KitPreviewCommand(PreviewMenus menus) {
        this.menus = menus;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Run this command in game.");
            return true;
        }
        if (!player.hasPermission("kitpreview.use")) {
            player.sendMessage("You do not have permission to preview kits.");
            return true;
        }
        if (args.length == 0) {
            menus.catalog(player, 0);
            return true;
        }
        if (args.length > 1 && args[0].equalsIgnoreCase("open")) {
            open(player, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            return true;
        }
        player.sendMessage("Usage: /" + label + " [open <kit>]");
        return true;
    }

    private void open(Player player, String key) {
        var matches = menus.visibleKits(player).stream().filter(kit -> kit.id().equalsIgnoreCase(key)
                || (!key.contains(":") && kit.name().equalsIgnoreCase(key))).toList();
        if (matches.isEmpty()) {
            player.sendMessage("This kit is unavailable.");
        } else if (matches.size() > 1) {
            player.sendMessage("Multiple kits match. Use " + String.join(", ", matches.stream().map(KitSummary::id).toList()));
        } else {
            menus.preview(player, matches.getFirst().id(), 0, 0);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || !player.hasPermission("kitpreview.use")) {
            return List.of();
        }
        if (args.length == 1) {
            return "open".startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of("open") : List.of();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("open")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return menus.visibleKits(player).stream().map(KitSummary::id)
                    .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return List.of();
    }
}
