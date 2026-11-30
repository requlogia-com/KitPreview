package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.provider.EssentialsKitProvider;
import com.requlogia.kitpreview.provider.KitProviders;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.Base64;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class AdminMenus {
    private final KitPreviewPlugin plugin;
    private final KitProviders providers;
    private final PreviewStyles styles;
    private final PreviewMenus previews;

    public AdminMenus(KitPreviewPlugin plugin, KitProviders providers, PreviewStyles styles, PreviewMenus previews) {
        this.plugin = plugin;
        this.providers = providers;
        this.styles = styles;
        this.previews = previews;
    }

    public void catalog(Player player, int requestedPage) {
        if (!canManage(player)) {
            return;
        }
        var settings = MenuSettings.read(plugin);
        var kits = providers.kits();
        var slots = settings.catalogSlots();
        int count = Math.max(1, Math.ceilDiv(kits.size(), slots.size()));
        int page = Math.clamp(requestedPage, 0, count - 1);
        int start = page * slots.size();
        var view = new MenuView(plugin, plugin.messages().text("admin.catalog"));
        for (int index = start; index < Math.min(start + slots.size(), kits.size()); index++) {
            var kit = kits.get(index);
            var style = styles.get(kit);
            view.put(slots.get(index - start), MenuView.label(style.icon(settings), "&f" + style.displayName(kit),
                    "&7" + kit.id(), status(kit, style)), click -> edit(player, kit.id(), page));
        }
        if (kits.isEmpty()) {
            view.put(22, MenuView.icon(Material.BARRIER, plugin.messages().text("admin.empty")));
        }
        PreviewMenus.controls(view, plugin.messages(), page, count, next -> catalog(player, next));
        view.footer(settings.footer());
        view.show(player);
    }

    private void edit(Player player, String id, int catalogPage) {
        if (!canManage(player)) {
            return;
        }
        var kit = providers.kits().stream().filter(candidate -> candidate.id().equals(id)).findFirst().orElse(null);
        if (kit == null) {
            player.sendMessage(plugin.messages().text("preview.unavailable"));
            return;
        }
        var settings = MenuSettings.read(plugin);
        var style = styles.get(kit);
        var view = new MenuView(plugin, plugin.messages().text("admin.title", style.displayName(kit)));
        view.put(10, MenuView.label(style.icon(settings), plugin.messages().text("admin.icon"), plugin.messages().text("admin.icon-copy"),
                plugin.messages().text("admin.icon-reset")), click -> changeIcon(player, kit, catalogPage, click));
        view.put(12, MenuView.icon(Material.ITEM_FRAME, plugin.messages().text("admin.layout", style.layout(settings)),
                plugin.messages().text("admin.layout-switch"), plugin.messages().text("admin.layout-reset")), click ->
                update(player, kit, catalogPage, section -> {
                    var current = PreviewLayout.parse(section.getString("layout"), settings.layout());
                    var next = current == PreviewLayout.GRID ? PreviewLayout.INVENTORY : PreviewLayout.GRID;
                    section.set("layout", click == ClickType.RIGHT ? null : next.name());
                }));
        view.put(14, MenuView.icon(style.hidden() ? Material.RED_DYE : Material.LIME_DYE,
                visibility(style), plugin.messages().text("admin.visibility-toggle")), click ->
                update(player, kit, catalogPage, section -> section.set("hidden", section.getBoolean("hidden") ? null : true)));
        view.put(16, MenuView.icon(Material.SPYGLASS, plugin.messages().text("admin.open-preview")), click ->
                previews.adminPreview(player, id, 0, () -> edit(player, id, catalogPage)));
        if (canEditContents(player)) {
            view.put(31, MenuView.icon(Material.WRITABLE_BOOK, plugin.messages().text("admin.edit")), click ->
                    editContents(player, kit, () -> edit(player, id, catalogPage)));
        }
        view.put(49, MenuView.icon(Material.COMPASS, plugin.messages().text("admin.back")), click -> catalog(player, catalogPage));
        view.footer(settings.footer());
        view.show(player);
    }

    private void editContents(Player player, KitSummary kit, Runnable back) {
        if (!canEditContents(player)) {
            return;
        }
        var provider = providers.provider(kit.provider());
        if (provider.isEmpty()) {
            player.sendMessage(plugin.messages().text("admin.provider-offline"));
            return;
        }
        if (provider.get() instanceof EssentialsKitProvider essentials) {
            try {
                var editor = essentials.editor(kit);
                new EssentialsEditorMenu(plugin, player, editor, kit.name(), back).show(0);
            } catch (Exception | LinkageError exception) {
                plugin.getLogger().log(Level.WARNING, "Could not open the editor for " + kit.id(), exception);
                player.sendMessage(plugin.messages().text("admin.editor-failed"));
            }
        } else if (kit.provider().equals("cmi")) {
            if (!player.hasPermission("cmi.command.kiteditor")) {
                player.sendMessage(plugin.messages().text("admin.cmi-permission"));
                return;
            }
            if (!player.performCommand("cmi:cmi kiteditor")) {
                player.sendMessage(plugin.messages().text("admin.cmi-unavailable"));
            }
        }
    }

    private void changeIcon(Player player, KitSummary kit, int page, ClickType click) {
        var held = player.getInventory().getItemInMainHand();
        if (click == ClickType.LEFT && held.getType().isAir()) {
            player.sendMessage(plugin.messages().text("admin.icon-required"));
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
            player.sendMessage(plugin.messages().text("admin.save-failed"));
        }
    }

    private String status(KitSummary kit, PreviewStyles.Style style) {
        if (!kit.enabled()) {
            return plugin.messages().text("admin.disabled");
        }
        return visibility(style);
    }

    private String visibility(PreviewStyles.Style style) {
        return style.hidden() ? plugin.messages().text("admin.hidden") : plugin.messages().text("admin.visible");
    }

    private static boolean canManage(Player player) {
        return player.hasPermission("kitpreview.admin");
    }

    static boolean canEditContents(Player player) {
        return canManage(player) && player.hasPermission("kitpreview.edit.contents");
    }
}
