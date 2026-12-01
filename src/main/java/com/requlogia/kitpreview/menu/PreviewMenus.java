package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.config.Messages;
import com.requlogia.kitpreview.provider.KitContents;
import com.requlogia.kitpreview.provider.KitProviders;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.logging.Level;

public final class PreviewMenus {
    private final KitPreviewPlugin plugin;
    private final KitProviders providers;
    private final PreviewStyles styles;

    public PreviewMenus(KitPreviewPlugin plugin, KitProviders providers, PreviewStyles styles) {
        this.plugin = plugin;
        this.providers = providers;
        this.styles = styles;
    }

    public List<KitSummary> visibleKits(Player player) {
        return providers.kits().stream().filter(kit -> kit.canView(player) && !styles.get(kit).hidden()).toList();
    }

    public void catalog(Player player, int requestedPage) {
        if (!player.hasPermission("kitpreview.use")) {
            return;
        }
        var settings = MenuSettings.read(plugin);
        var view = new MenuView(plugin, settings.catalogTitle());
        var kits = visibleKits(player);
        var slots = settings.catalogSlots();
        int count = Math.max(1, Math.ceilDiv(kits.size(), slots.size()));
        int page = Math.clamp(requestedPage, 0, count - 1);
        int start = page * slots.size();
        for (int index = start; index < Math.min(start + slots.size(), kits.size()); index++) {
            var kit = kits.get(index);
            var style = styles.get(kit);
            view.put(slots.get(index - start), cardIcon(plugin, kit, style, settings),
                    click -> preview(player, kit.id(), 0, page));
        }
        if (kits.isEmpty()) {
            view.put(22, MenuView.icon(Material.BARRIER, plugin.messages().text("preview.empty")));
        }
        controls(view, plugin.messages(), page, count, next -> catalog(player, next));
        view.footer(settings.footer());
        view.show(player);
    }

    static ItemStack cardIcon(KitPreviewPlugin plugin, KitSummary kit, PreviewStyles.Style style, MenuSettings settings) {
        var card = style.card().withDefaults(CatalogCard.defaults(plugin.getConfig(), kit));
        String name = style.displayName(kit);
        String hint = plugin.messages().text("preview.click");
        var lore = card.lore().stream().map(line -> card.render(line, kit, name, hint)).toArray(String[]::new);
        return MenuView.label(style.icon(settings), card.render(card.name(), kit, name, hint), lore);
    }

    public void preview(Player player, String id, int requestedPage, int catalogPage) {
        showPreview(player, id, requestedPage, false, () -> catalog(player, catalogPage));
    }

    void adminPreview(Player player, String id, int requestedPage, Runnable back) {
        showPreview(player, id, requestedPage, true, back);
    }

    private void showPreview(Player player, String id, int requestedPage, boolean admin, Runnable back) {
        if (!player.hasPermission(admin ? "kitpreview.admin" : "kitpreview.use")) {
            return;
        }
        var kits = admin ? providers.kits() : visibleKits(player);
        var summary = kits.stream().filter(kit -> kit.id().equals(id)).findFirst();
        if (summary.isEmpty()) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("preview.unavailable")));
            return;
        }
        var kit = summary.get();
        KitContents contents;
        try {
            contents = providers.provider(kit.provider()).orElseThrow().contents(kit, player);
        } catch (Exception | LinkageError exception) {
            plugin.getLogger().log(Level.WARNING, "Could not read kit " + kit.id(), exception);
            player.sendMessage(MenuView.colorize(plugin.messages().text("preview.load-failed")));
            return;
        }
        var settings = MenuSettings.read(plugin);
        var style = styles.get(kit);
        var slots = contents.items().stream().map(KitContents.Entry::slot).toList();
        var pages = style.layout(settings).place(slots, settings.gridSlots());
        int page = Math.clamp(requestedPage, 0, pages.size() - 1);
        var view = new MenuView(plugin, style.title(kit, settings));
        for (var placement : pages.get(page)) {
            view.put(placement.menuSlot(), contents.items().get(placement.item()).item());
        }
        if (contents.items().isEmpty()) {
            view.put(22, MenuView.icon(Material.BARRIER, plugin.messages().text("preview.empty-items")));
        }
        if (contents.unreadable() > 0) {
            view.put(51, MenuView.icon(Material.PAPER, plugin.messages().text("preview.unreadable", contents.unreadable())));
        }
        view.put(49, MenuView.icon(Material.COMPASS, plugin.messages().text("navigation.back")), click -> back.run());
        controls(view, plugin.messages(), page, pages.size(), next -> showPreview(player, id, next, admin, back));
        view.footer(settings.footer());
        view.show(player);
    }

    static void controls(MenuView view, Messages messages, int page, int count, java.util.function.IntConsumer show) {
        if (page > 0) {
            view.put(45, MenuView.icon(Material.ARROW, messages.text("navigation.previous")), click -> show.accept(page - 1));
        }
        if (page + 1 < count) {
            view.put(53, MenuView.icon(Material.ARROW, messages.text("navigation.next")), click -> show.accept(page + 1));
        }
        if (count > 1) {
            view.put(47, MenuView.icon(Material.MAP, messages.text("navigation.page", page + 1, count)));
        }
    }

    public void closeAll(boolean shuttingDown) {
        MenuView.closeAll(plugin, shuttingDown);
    }
}
