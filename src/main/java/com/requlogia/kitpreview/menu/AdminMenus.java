package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.provider.EssentialsKitProvider;
import com.requlogia.kitpreview.provider.KitProviders;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.Base64;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class AdminMenus {
    private final JavaPlugin plugin;
    private final KitProviders providers;
    private final PreviewStyles styles;
    private final PreviewMenus previews;

    public AdminMenus(JavaPlugin plugin, KitProviders providers, PreviewStyles styles, PreviewMenus previews) {
        this.plugin = plugin;
        this.providers = providers;
        this.styles = styles;
        this.previews = previews;
    }

    public void catalog(Player player, int requestedPage) {
        if (!canManage(player)) {
            return;
        }
        var settings = MenuSettings.read(plugin.getConfig());
        var kits = providers.kits();
        var slots = settings.catalogSlots();
        int count = Math.max(1, Math.ceilDiv(kits.size(), slots.size()));
        int page = Math.clamp(requestedPage, 0, count - 1);
        int start = page * slots.size();
        var view = new MenuView(plugin, "&8Manage kits");
        for (int index = start; index < Math.min(start + slots.size(), kits.size()); index++) {
            var kit = kits.get(index);
            var style = styles.get(kit);
            view.put(slots.get(index - start), MenuView.label(style.icon(settings), "&f" + style.displayName(kit),
                    "&7" + kit.id(), status(kit, style)), click -> edit(player, kit.id(), page));
        }
        if (kits.isEmpty()) {
            view.put(22, MenuView.icon(Material.BARRIER, "&cNo supported kits found"));
        }
        PreviewMenus.controls(view, page, count, next -> catalog(player, next));
        view.footer(settings.footer());
        view.show(player);
    }

    private void edit(Player player, String id, int catalogPage) {
        if (!canManage(player)) {
            return;
        }
        var kit = providers.kits().stream().filter(candidate -> candidate.id().equals(id)).findFirst().orElse(null);
        if (kit == null) {
            player.sendMessage("This kit is unavailable.");
            return;
        }
        var settings = MenuSettings.read(plugin.getConfig());
        var style = styles.get(kit);
        var view = new MenuView(plugin, "&8Manage &7| &f" + style.displayName(kit));
        view.put(10, MenuView.label(style.icon(settings), "&eCatalog icon", "&7Left-click: copy your held item",
                "&7Right-click: use the default icon"), click -> changeIcon(player, kit, catalogPage, click));
        view.put(12, MenuView.icon(Material.ITEM_FRAME, "&eLayout: &f" + style.layout(settings),
                "&7Left-click: switch layout", "&7Right-click: use the default layout"), click ->
                update(player, kit, catalogPage, section -> {
                    var current = PreviewLayout.parse(section.getString("layout"), settings.layout());
                    var next = current == PreviewLayout.GRID ? PreviewLayout.INVENTORY : PreviewLayout.GRID;
                    section.set("layout", click == ClickType.RIGHT ? null : next.name());
                }));
        view.put(14, MenuView.icon(style.hidden() ? Material.RED_DYE : Material.LIME_DYE,
                visibility(style), "&7Click to toggle public visibility"), click ->
                update(player, kit, catalogPage, section -> section.set("hidden", section.getBoolean("hidden") ? null : true)));
        view.put(16, MenuView.icon(Material.SPYGLASS, "&eOpen preview"), click ->
                previews.adminPreview(player, id, 0, () -> edit(player, id, catalogPage)));
        if (canEditContents(player)) {
            view.put(31, MenuView.icon(Material.WRITABLE_BOOK, "&eEdit kit contents"), click ->
                    editContents(player, kit, () -> edit(player, id, catalogPage)));
        }
        view.put(49, MenuView.icon(Material.COMPASS, "&eBack to management"), click -> catalog(player, catalogPage));
        view.footer(settings.footer());
        view.show(player);
    }

    private void editContents(Player player, KitSummary kit, Runnable back) {
        if (!canEditContents(player)) {
            return;
        }
        var provider = providers.provider(kit.provider());
        if (provider.isEmpty()) {
            player.sendMessage("The kit provider is unavailable.");
            return;
        }
        if (provider.get() instanceof EssentialsKitProvider essentials) {
            try {
                var editor = essentials.editor(kit);
                new EssentialsEditorMenu(plugin, player, editor, kit.name(), back).show(0);
            } catch (Exception | LinkageError exception) {
                plugin.getLogger().log(Level.WARNING, "Could not open the editor for " + kit.id(), exception);
                player.sendMessage(exception instanceof IOException ? exception.getMessage()
                        : "The kit editor could not be opened. Check the server log.");
            }
        } else if (kit.provider().equals("cmi")) {
            if (!player.hasPermission("cmi.command.kiteditor")) {
                player.sendMessage("You need cmi.command.kiteditor to open the CMI kit editor.");
                return;
            }
            if (!player.performCommand("cmi:cmi kiteditor")) {
                player.sendMessage("The CMI kit editor command is unavailable.");
            }
        }
    }

    private void changeIcon(Player player, KitSummary kit, int page, ClickType click) {
        var held = player.getInventory().getItemInMainHand();
        if (click == ClickType.LEFT && held.getType().isAir()) {
            player.sendMessage("Hold the item you want to use as the catalog icon.");
            return;
        }
        update(player, kit, page, section -> {
            section.set("icon-material", null);
            section.set("icon-data", click == ClickType.RIGHT ? null
                    : Base64.getEncoder().encodeToString(held.asOne().serializeAsBytes()));
        });
    }

    private void update(Player player, KitSummary kit, int page, Consumer<ConfigurationSection> mutation) {
        if (!canManage(player)) {
            return;
        }
        try {
            styles.update(kit, mutation);
            edit(player, kit.id(), page);
        } catch (Exception exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save preview " + kit.id(), exception);
            player.sendMessage("The preview settings could not be saved. Check the server log.");
        }
    }

    private static String status(KitSummary kit, PreviewStyles.Style style) {
        if (!kit.enabled()) {
            return "&cDisabled in the kit provider";
        }
        return visibility(style);
    }

    private static String visibility(PreviewStyles.Style style) {
        return style.hidden() ? "&cHidden from players" : "&aVisible to permitted players";
    }

    private static boolean canManage(Player player) {
        return player.hasPermission("kitpreview.admin");
    }

    static boolean canEditContents(Player player) {
        return canManage(player) && player.hasPermission("kitpreview.edit.contents");
    }
}
