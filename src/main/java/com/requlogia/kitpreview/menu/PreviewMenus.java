package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.config.Messages;
import com.requlogia.kitpreview.provider.KitContents;
import com.requlogia.kitpreview.provider.KitProviders;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;
import java.util.logging.Level;
import java.util.stream.Collectors;

public final class PreviewMenus {
    private static final int FOOTER_ROW = 45;
    private static final int BACK_SLOT = 49;
    private static final int PAGE_OFFSET = 2;
    private static final int NEXT_OFFSET = 8;

    private final KitPreviewPlugin plugin;
    private final KitProviders providers;
    private final PreviewStyles styles;

    public PreviewMenus(KitPreviewPlugin plugin, KitProviders providers, PreviewStyles styles) {
        this.plugin = plugin;
        this.providers = providers;
        this.styles = styles;
    }

    public List<KitSummary> visibleKits(Player player) {
        return providers.kits().stream()
                .filter(kit -> kit.canView(player) && !styles.get(kit).hidden())
                .collect(Collectors.toList());
    }

    public void catalog(Player player, int requestedPage) {
        if (!player.hasPermission("kitpreview.use")) {
            return;
        }
        MenuSettings settings = MenuSettings.read(plugin);
        MenuView view = new MenuView(plugin, settings.catalogTitle());
        List<KitSummary> kits = visibleKits(player);
        List<Integer> slots = settings.catalogSlots();
        int count = MenuView.pageCount(kits.size(), slots.size());
        int page = MenuView.clamp(requestedPage, 0, count - 1);
        int start = page * slots.size();
        for (int index = start; index < Math.min(start + slots.size(), kits.size()); index++) {
            KitSummary kit = kits.get(index);
            PreviewStyles.Style style = styles.get(kit);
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
        CatalogCard card = style.card().withDefaults(CatalogCard.defaults(plugin.getConfig(), kit));
        String name = style.displayName(kit);
        String hint = plugin.messages().text("preview.click");
        String[] lore = card.lore().stream().map(line -> card.render(line, kit, name, hint)).toArray(String[]::new);
        return MenuView.label(style.icon(settings), card.render(card.name(), kit, name, hint), lore);
    }

    public void preview(Player player, String id, int requestedPage, int catalogPage) {
        showPreview(player, id, requestedPage, false, () -> catalog(player, catalogPage), true);
    }

    void adminPreview(Player player, String id, int requestedPage, Runnable back) {
        showPreview(player, id, requestedPage, true, back, true);
    }

    private void showPreview(Player player, String id, int requestedPage, boolean admin, Runnable back, boolean announce) {
        if (!player.hasPermission(admin ? "kitpreview.admin" : "kitpreview.use")) {
            return;
        }
        List<KitSummary> kits = admin ? providers.kits() : visibleKits(player);
        Optional<KitSummary> summary = kits.stream().filter(kit -> kit.id().equals(id)).findFirst();
        if (!summary.isPresent()) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("preview.unavailable")));
            return;
        }
        KitSummary kit = summary.get();
        KitContents contents;
        try {
            contents = providers.provider(kit.provider()).orElseThrow(IllegalStateException::new).contents(kit, player);
        } catch (Exception | LinkageError exception) {
            plugin.getLogger().log(Level.WARNING, "Could not read kit " + kit.id(), exception);
            player.sendMessage(MenuView.colorize(plugin.messages().text("preview.load-failed")));
            return;
        }
        MenuSettings settings = MenuSettings.read(plugin);
        PreviewStyles.Style style = styles.get(kit);
        List<Integer> slots = contents.items().stream().map(KitContents.Entry::slot).collect(Collectors.toList());
        PreviewLayout layout = style.layout(settings);
        List<List<PreviewLayout.Placement>> pages = admin
                ? layout.place(slots, settings.gridSlots())
                : playerPages(layout, slots, settings.gridSlots());
        int page = MenuView.clamp(requestedPage, 0, pages.size() - 1);
        MenuView view = new MenuView(plugin, style.title(kit, settings));
        for (PreviewLayout.Placement placement : pages.get(page)) {
            view.put(placement.menuSlot(), contents.items().get(placement.item()).item());
        }
        Messages messages = plugin.messages();
        IntConsumer changePage = next -> showPreview(player, id, next, admin, back, false);
        if (admin) {
            view.openControlsOnShiftRight(() -> showControls(player, page, pages.size(), changePage, back));
        } else {
            String command = style.backCommand(plugin.getConfig().getString("menu.back-command"));
            view.put(BACK_SLOT, MenuView.icon(Material.COMPASS, messages.text("navigation.back")),
                    click -> goBack(player, command, back));
            controls(view, messages, page, pages.size(), changePage);
        }
        view.show(player);
        if (announce && view.isOpenFor(player)) {
            if (admin) {
                player.sendMessage(MenuView.colorize(messages.text("navigation.controls-hint")));
            }
            if (contents.items().isEmpty()) {
                player.sendMessage(MenuView.colorize(messages.text("preview.empty-items")));
            }
            if (contents.unreadable() > 0) {
                player.sendMessage(MenuView.colorize(messages.text("preview.unreadable", contents.unreadable())));
            }
        }
    }

    static List<List<PreviewLayout.Placement>> playerPages(PreviewLayout layout, List<Integer> slots,
                                                           List<Integer> gridSlots) {
        List<List<PreviewLayout.Placement>> pages = layout.place(slots, gridSlots, Collections.singletonList(BACK_SLOT));
        return pages.size() <= 1 ? pages : layout.place(slots, gridSlots,
                Arrays.asList(FOOTER_ROW, FOOTER_ROW + PAGE_OFFSET, BACK_SLOT, FOOTER_ROW + NEXT_OFFSET));
    }

    private void goBack(Player player, String command, Runnable back) {
        if (!player.hasPermission("kitpreview.use")) {
            return;
        }
        if (command.isEmpty()) {
            back.run();
        } else {
            player.closeInventory();
            player.performCommand(command);
        }
    }

    private void showControls(Player player, int page, int count, IntConsumer show, Runnable back) {
        if (!player.hasPermission("kitpreview.admin")) {
            return;
        }
        Messages messages = plugin.messages();
        MenuView view = new MenuView(plugin, messages.text("navigation.controls-title"), 27);
        view.put(13, MenuView.icon(Material.CHEST, messages.text("navigation.resume")), click -> show.accept(page));
        view.put(16, MenuView.icon(Material.COMPASS, messages.text("navigation.back")), click -> back.run());
        controls(view, messages, page, count, show, 18);
        view.show(player);
    }

    static void controls(MenuView view, Messages messages, int page, int count, IntConsumer show) {
        controls(view, messages, page, count, show, FOOTER_ROW);
    }

    static void controls(MenuView view, Messages messages, int page, int count, IntConsumer show, int row) {
        if (page > 0) {
            view.put(row, MenuView.icon(Material.ARROW, messages.text("navigation.previous")), click -> show.accept(page - 1));
        }
        if (page + 1 < count) {
            view.put(row + NEXT_OFFSET, MenuView.icon(Material.ARROW, messages.text("navigation.next")),
                    click -> show.accept(page + 1));
        }
        if (count > 1) {
            view.put(row + PAGE_OFFSET, MenuView.icon(Material.MAP, messages.text("navigation.page", page + 1, count)));
        }
    }

    public void closeAll(boolean shuttingDown) {
        MenuView.closeAll(plugin, shuttingDown);
    }
}
