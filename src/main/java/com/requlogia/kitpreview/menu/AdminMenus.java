package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.config.Messages;
import com.requlogia.kitpreview.provider.EssentialsKitEditor;
import com.requlogia.kitpreview.provider.EssentialsKitProvider;
import com.requlogia.kitpreview.provider.KitProvider;
import com.requlogia.kitpreview.provider.KitProviders;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Optional;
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
        MenuSettings settings = MenuSettings.read(plugin);
        List<KitSummary> kits = providers.kits();
        List<Integer> slots = settings.catalogSlots();
        int count = MenuView.pageCount(kits.size(), slots.size());
        int page = MenuView.clamp(requestedPage, 0, count - 1);
        int start = page * slots.size();
        MenuView view = new MenuView(plugin, plugin.messages().text("admin.catalog"));
        for (int index = start; index < Math.min(start + slots.size(), kits.size()); index++) {
            KitSummary kit = kits.get(index);
            PreviewStyles.Style style = styles.get(kit);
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
        KitSummary kit = providers.kits().stream().filter(candidate -> candidate.id().equals(id)).findFirst().orElse(null);
        if (kit == null) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("preview.unavailable")));
            return;
        }
        MenuSettings settings = MenuSettings.read(plugin);
        PreviewStyles.Style style = styles.get(kit);
        Messages messages = plugin.messages();
        MenuView view = new MenuView(plugin, messages.text("admin.title", style.displayName(kit)));
        view.put(10, MenuView.label(style.icon(settings), plugin.messages().text("admin.icon"), plugin.messages().text("admin.icon-copy"),
                plugin.messages().text("admin.icon-reset")), click -> changeIcon(player, kit, catalogPage, click));
        view.put(12, MenuView.icon(Material.ITEM_FRAME, plugin.messages().text("admin.layout", style.layout(settings)),
                plugin.messages().text("admin.layout-switch"), plugin.messages().text("admin.layout-reset")), click ->
                update(player, kit, catalogPage, section -> {
                    PreviewLayout current = PreviewLayout.parse(section.getString("layout"), settings.layout());
                    PreviewLayout next = current == PreviewLayout.GRID ? PreviewLayout.INVENTORY : PreviewLayout.GRID;
                    section.set("layout", click == ClickType.RIGHT ? null : next.name());
                }));
        view.put(14, MenuView.icon(style.hidden() ? Materials.stack("RED_DYE", "ROSE_RED") : Materials.stack("LIME_DYE"),
                visibility(style), plugin.messages().text("admin.visibility-toggle")), click ->
                update(player, kit, catalogPage, section -> section.set("hidden", section.getBoolean("hidden") ? null : true)));
        view.put(16, MenuView.icon(Materials.stack("SPYGLASS", "ENDER_EYE"), plugin.messages().text("admin.open-preview")), click ->
                previews.adminPreview(player, id, 0, () -> edit(player, id, catalogPage)));
        view.put(28, MenuView.icon(Material.PAPER, plugin.messages().text("admin.card")), click ->
                editCard(player, kit, catalogPage));
        String command = style.backCommand(plugin.getConfig().getString("menu.back-command"));
        String commandLabel = messages.text("admin.back-command");
        view.put(34, MenuView.icon(Material.COMPASS, commandLabel,
                command.isEmpty() ? messages.text("admin.back-command-catalog") : "&f/" + command,
                messages.text("admin.back-command-actions")), click ->
                editText(player, kit, click, "back-command", commandLabel, command,
                        () -> edit(player, kit.id(), catalogPage)));
        if (canEditContents(player)) {
            view.put(31, MenuView.icon(Materials.stack("WRITABLE_BOOK"), plugin.messages().text("admin.edit")), click ->
                    editContents(player, kit, () -> edit(player, id, catalogPage)));
        }
        view.put(49, MenuView.icon(Material.COMPASS, plugin.messages().text("admin.back")), click -> catalog(player, catalogPage));
        view.footer(settings.footer());
        view.show(player);
    }

    private void editCard(Player player, KitSummary kit, int catalogPage) {
        if (!canManage(player)) {
            return;
        }
        MenuSettings settings = MenuSettings.read(plugin);
        PreviewStyles.Style style = styles.get(kit);
        CatalogCard card = style.card().withDefaults(CatalogCard.defaults(plugin.getConfig(), kit));
        Messages messages = plugin.messages();
        Runnable returnToCard = () -> editCard(player, kit, catalogPage);
        MenuView view = new MenuView(plugin, messages.text("admin.card"));
        view.put(4, PreviewMenus.cardIcon(plugin, kit, style, settings));
        view.put(10, MenuView.icon(Material.NAME_TAG, messages.text("admin.card-name"), messages.text("admin.card-reset")),
                click -> editText(player, kit, click, "catalog-name", messages.text("admin.card-name"),
                        card.name(), returnToCard));
        view.put(12, MenuView.icon(Materials.stack("WRITABLE_BOOK"), messages.text("admin.card-lore")),
                click -> editLore(player, kit, catalogPage, 0));
        view.put(14, MenuView.icon(Material.MAP, messages.text("admin.card-provider"), messages.text("admin.card-reset"),
                        "&7" + card.providerLabel()),
                click -> editText(player, kit, click, "provider-label", messages.text("admin.card-provider"),
                        card.providerLabel(), returnToCard));
        view.put(16, MenuView.label(style.icon(settings), messages.text("admin.icon"), messages.text("admin.icon-copy"),
                messages.text("admin.icon-reset")), click -> changeIcon(player, kit, returnToCard, click));
        view.put(49, MenuView.icon(Material.COMPASS, messages.text("navigation.back")), click -> edit(player, kit.id(), catalogPage));
        view.footer(settings.footer());
        view.show(player);
    }

    private void editText(Player player, KitSummary kit, ClickType click, String key, String label,
                          String initial, Runnable back) {
        if (click == ClickType.RIGHT) {
            update(player, kit, back, section -> section.set(key, null));
        } else {
            AnvilTextInput.show(plugin, player, label, initial, key.equals("back-command"), () -> canManage(player),
                    value -> update(player, kit, back, section -> section.set(key, value)), back);
        }
    }

    private void editLore(Player player, KitSummary kit, int catalogPage, int requestedPage) {
        if (!canManage(player)) {
            return;
        }
        CatalogCard defaults = CatalogCard.defaults(plugin.getConfig(), kit);
        List<String> lines = styles.get(kit).card().withDefaults(defaults).lore();
        Messages messages = plugin.messages();
        MenuView view = new MenuView(plugin, messages.text("admin.card-lore"));
        int count = MenuView.pageCount(lines.size(), 45);
        int page = MenuView.clamp(requestedPage, 0, count - 1);
        int start = page * 45;
        Runnable returnToLore = () -> editLore(player, kit, catalogPage, page);
        for (int index = start; index < Math.min(start + 45, lines.size()); index++) {
            int line = index;
            view.put(index - start, MenuView.icon(Material.PAPER, messages.text("admin.card-lore-line", index + 1),
                    lines.get(index), messages.text("admin.card-lore-actions")), click -> {
                if (click == ClickType.RIGHT) {
                    updateLore(player, kit, defaults, lines, returnToLore, updated -> updated.remove(line));
                } else {
                    AnvilTextInput.show(plugin, player, messages.text("admin.card-lore-line", line + 1),
                            lines.get(line), () -> canManage(player),
                            value -> updateLore(player, kit, defaults, lines, returnToLore, updated -> updated.set(line, value)),
                            returnToLore);
                }
            });
        }
        view.put(46, MenuView.icon(Materials.stack("WRITABLE_BOOK"), messages.text("admin.card-lore-add")), click ->
                AnvilTextInput.show(plugin, player, messages.text("admin.card-lore-add"), "", () -> canManage(player),
                        value -> updateLore(player, kit, defaults, null,
                                () -> editLore(player, kit, catalogPage, Integer.MAX_VALUE), updated -> updated.add(value)),
                        returnToLore));
        view.put(48, MenuView.icon(Material.BARRIER, messages.text("admin.card-lore-clear")), click ->
                update(player, kit, returnToLore, section -> section.set("catalog-lore", Collections.emptyList())));
        view.put(50, MenuView.icon(Material.ENDER_PEARL, messages.text("admin.card-lore-reset")), click ->
                update(player, kit, returnToLore, section -> section.set("catalog-lore", null)));
        view.put(49, MenuView.icon(Material.COMPASS, messages.text("navigation.back")), click -> editCard(player, kit, catalogPage));
        PreviewMenus.controls(view, messages, page, count, next -> editLore(player, kit, catalogPage, next));
        view.footer(MenuSettings.read(plugin).footer());
        view.show(player);
    }

    private void updateLore(Player player, KitSummary kit, CatalogCard defaults, List<String> expected,
                            Runnable back, Consumer<List<String>> mutation) {
        update(player, kit, back, section -> {
            List<String> current = CatalogCard.overrides(section).withDefaults(defaults).lore();
            if (expected != null && !expected.equals(current)) {
                throw new ConcurrentModificationException("The catalog lore changed");
            }
            List<String> updated = new ArrayList<>(current);
            mutation.accept(updated);
            section.set("catalog-lore", updated);
        });
    }

    private void editContents(Player player, KitSummary kit, Runnable back) {
        if (!canEditContents(player)) {
            return;
        }
        Optional<KitProvider> provider = providers.provider(kit.provider());
        if (!provider.isPresent()) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("admin.provider-offline")));
            return;
        }
        if (provider.get() instanceof EssentialsKitProvider) {
            EssentialsKitProvider essentials = (EssentialsKitProvider) provider.get();
            if (!essentials.supportsSlotEditing()) {
                player.sendMessage(MenuView.colorize(plugin.messages().text("admin.essentials-upgrade")));
                return;
            }
            try {
                EssentialsKitEditor editor = essentials.editor(kit);
                new EssentialsEditorMenu(plugin, player, editor, kit, styles, back).open();
            } catch (Exception | LinkageError exception) {
                plugin.getLogger().log(Level.WARNING, "Could not open the editor for " + kit.id(), exception);
                player.sendMessage(MenuView.colorize(plugin.messages().text("admin.editor-failed")));
            }
        } else if (kit.provider().equals("cmi")) {
            if (!player.hasPermission("cmi.command.kiteditor")) {
                player.sendMessage(MenuView.colorize(plugin.messages().text("admin.cmi-permission")));
                return;
            }
            if (!player.performCommand("cmi:cmi kiteditor")) {
                player.sendMessage(MenuView.colorize(plugin.messages().text("admin.cmi-unavailable")));
            }
        }
    }

    private void changeIcon(Player player, KitSummary kit, int page, ClickType click) {
        changeIcon(player, kit, () -> edit(player, kit.id(), page), click);
    }

    private void changeIcon(Player player, KitSummary kit, Runnable back, ClickType click) {
        ItemStack held = Materials.heldItem(player);
        if (click == ClickType.LEFT && Materials.isAir(held)) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("admin.icon-required")));
            return;
        }
        update(player, kit, back, section -> {
            section.set("icon-material", null);
            section.set("icon-data", null);
            section.set("icon-item", click == ClickType.RIGHT ? null : MenuView.single(held));
        });
    }

    private void update(Player player, KitSummary kit, int page, Consumer<ConfigurationSection> mutation) {
        update(player, kit, () -> edit(player, kit.id(), page), mutation);
    }

    private void update(Player player, KitSummary kit, Runnable back, Consumer<ConfigurationSection> mutation) {
        if (!canManage(player)) {
            return;
        }
        try {
            styles.update(kit, mutation);
            back.run();
        } catch (ConcurrentModificationException exception) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("admin.card-conflict")));
            back.run();
        } catch (Exception exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save preview " + kit.id(), exception);
            player.sendMessage(MenuView.colorize(plugin.messages().text("admin.save-failed")));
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
