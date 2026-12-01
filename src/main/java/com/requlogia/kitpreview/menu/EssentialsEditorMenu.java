package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.PlatformScheduler;
import com.requlogia.kitpreview.provider.EssentialsKitEditor;
import com.requlogia.kitpreview.provider.EssentialsKitEditor.EditableItem;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;

final class EssentialsEditorMenu {
    private final KitPreviewPlugin plugin;
    private final Player player;
    private final EssentialsKitEditor draft;
    private final KitSummary kit;
    private final PreviewStyles styles;
    private final Runnable back;
    private final NamespacedKey cursorKey;
    private EditableItem picked;
    private int pickedSlot;

    EssentialsEditorMenu(KitPreviewPlugin plugin, Player player, EssentialsKitEditor draft, KitSummary kit,
                         PreviewStyles styles, Runnable back) {
        this.plugin = plugin;
        this.player = player;
        this.draft = draft;
        this.kit = kit;
        this.styles = styles;
        this.back = back;
        cursorKey = cursorKey(plugin);
    }

    void show(int requestedPage) {
        if (!AdminMenus.canEditContents(player)) {
            return;
        }
        var items = draft.items();
        var pages = PreviewLayout.INVENTORY.place(items.stream().map(EditableItem::inventorySlot).toList(),
                MenuSettings.CONTENT_SLOTS);
        int page = Math.clamp(requestedPage, 0, pages.size() - 1);
        var view = new MenuView(plugin, plugin.messages().text("editor.title", kit.name()));
        var rows = new EditableItem[45];
        for (var placement : pages.get(page)) {
            var entry = items.get(placement.item());
            rows[placement.menuSlot()] = entry;
            view.put(placement.menuSlot(), editorIcon(entry));
        }
        view.editClicks(event -> click(event, rows, page), event -> drag(event, rows, page),
                event -> clearCursor(plugin, event.getView()));
        if (picked != null) {
            view.put(46, MenuView.label(editorIcon(picked), plugin.messages().text("editor.selected"), plugin.messages().text("editor.place")),
                    click -> {
                        picked = null;
                        show(page);
                    });
        }
        view.put(48, MenuView.icon(Material.BOOK, plugin.messages().text("editor.help"), plugin.messages().text("editor.help-move"),
                plugin.messages().text("editor.help-details"),
                plugin.messages().text("editor.help-copy")));
        view.put(49, MenuView.icon(Material.COMPASS, plugin.messages().text("navigation.back"), plugin.messages().text("editor.discard")), click -> back.run());
        view.put(52, MenuView.icon(draft.changed() ? Material.EMERALD : Material.GRAY_DYE,
                draft.changed() ? plugin.messages().text("editor.save") : plugin.messages().text("editor.no-changes")), click -> save());
        PreviewMenus.controls(view, plugin.messages(), page, pages.size(), this::show);
        view.footer(MenuSettings.read(plugin).footer());
        view.show(player);
        if (picked != null && view.isOpenFor(player)) {
            var cursor = MenuView.single(editorIcon(picked));
            MenuView.editMeta(cursor, meta -> meta.getPersistentDataContainer().set(cursorKey, PersistentDataType.BYTE, (byte) 1));
            player.setItemOnCursor(cursor);
        }
    }

    private void click(InventoryClickEvent event, EditableItem[] rows, int page) {
        int slot = event.getRawSlot();
        if (isEditorCursor(event.getCursor())) {
            boolean wasCancelled = event.isCancelled();
            event.setCancelled(true);
            if (!wasCancelled && event.getClick() == ClickType.LEFT && page == 0 && slot >= 0 && slot <= 40) {
                editNextTick(event.getView(), () -> place(rows, slot, page));
            } else if (!wasCancelled && slot == 46 && (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT)) {
                editNextTick(event.getView(), () -> {
                    picked = null;
                    show(page);
                });
            }
            return;
        }
        if (slot >= 54) {
            if (event.isShiftClick() || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
            }
            return;
        }
        boolean wasCancelled = event.isCancelled();
        event.setCancelled(true);
        ClickType click = event.getClick();
        if (wasCancelled || slot < 0 || slot >= rows.length || (click != ClickType.LEFT && click != ClickType.RIGHT)) {
            return;
        }
        var cursor = event.getCursor();
        if (cursor != null && !cursor.getType().isAir()) {
            if (page == 0 && slot <= 40) {
                var stack = click == ClickType.RIGHT ? MenuView.single(cursor) : cursor.clone();
                editNextTick(event.getView(), () -> copy(stack, slot, rows));
            }
        } else if (click == ClickType.RIGHT && rows[slot] != null) {
            editNextTick(event.getView(), () -> itemOptions(rows[slot], page));
        } else if (click == ClickType.LEFT) {
            editNextTick(event.getView(), () -> place(rows, slot, page));
        }
    }

    private void drag(InventoryDragEvent event, EditableItem[] rows, int page) {
        var destinations = event.getRawSlots().stream().filter(slot -> slot < 54).toList();
        if (isEditorCursor(event.getOldCursor())) {
            boolean wasCancelled = event.isCancelled();
            event.setCancelled(true);
            if (!wasCancelled && page == 0 && event.getRawSlots().size() == 1 && destinations.size() == 1
                    && destinations.getFirst() <= 40) {
                editNextTick(event.getView(), () -> place(rows, destinations.getFirst(), page));
            }
            return;
        }
        if (destinations.isEmpty()) {
            return;
        }
        boolean wasCancelled = event.isCancelled();
        event.setCancelled(true);
        if (!wasCancelled && page == 0 && destinations.size() == 1 && destinations.getFirst() <= 40) {
            int slot = destinations.getFirst();
            var stack = event.getNewItems().get(slot).clone();
            editNextTick(event.getView(), () -> copy(stack, slot, rows));
        }
    }

    private boolean isEditorCursor(ItemStack item) {
        return isEditorCursor(item, cursorKey);
    }

    private static boolean isEditorCursor(ItemStack item, NamespacedKey key) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        var meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    static void clearCursor(Plugin plugin, InventoryView view) {
        if (isEditorCursor(InventoryViews.cursor(view), cursorKey(plugin))) {
            InventoryViews.setCursor(view, null);
        }
    }

    private static NamespacedKey cursorKey(Plugin plugin) {
        return new NamespacedKey(plugin, "kit-editor-cursor");
    }

    private void place(EditableItem[] rows, int slot, int page) {
        EditableItem target = rows[slot];
        if (picked == null) {
            if (target != null) {
                picked = target;
                pickedSlot = page == 0 ? PreviewLayout.inventorySlot(slot) : -1;
                show(0);
            }
            return;
        }
        if (page == 0 && slot <= 40) {
            if (target == null || target.row() != picked.row()) {
                pinCanvas(rows);
                draft.move(picked.row(), pickedSlot, PreviewLayout.inventorySlot(slot), target);
            }
            picked = null;
            show(0);
        }
    }

    private void copy(ItemStack stack, int slot, EditableItem[] rows) {
        try {
            draft.copyTo(stack, PreviewLayout.inventorySlot(slot), rows[slot]);
            pinCanvas(rows);
            picked = null;
            show(0);
        } catch (Exception | LinkageError exception) {
            report(exception);
        }
    }

    private void pinCanvas(EditableItem[] rows) {
        for (int slot = 0; slot <= 40; slot++) {
            if (rows[slot] != null) {
                draft.position(rows[slot].row(), PreviewLayout.inventorySlot(slot));
            }
        }
    }

    private ItemStack editorIcon(EditableItem entry) {
        return entry.icon() == null ? MenuView.icon(Material.BARRIER, plugin.messages().text("editor.unreadable")) : entry.icon().clone();
    }

    private void itemOptions(EditableItem entry, int page) {
        picked = null;
        var view = new MenuView(plugin, plugin.messages().text("editor.item-title"));
        view.put(4, editorIcon(entry));
        if (entry.icon() != null) {
            view.put(12, MenuView.icon(Material.NAME_TAG, plugin.messages().text("editor.name"), plugin.messages().text("editor.clear-name")), click -> {
                if (click == ClickType.RIGHT) {
                    updateItem(entry, page, item -> MenuView.editMeta(item, meta -> meta.setDisplayName(null)));
                } else {
                    textInput(plugin.messages().text("editor.name-title"), value -> updateItem(entry, page,
                            item -> MenuView.editMeta(item, meta -> meta.setDisplayName(MenuView.colorize(value)))),
                            () -> itemOptions(entry, page));
                }
            });
            view.put(14, MenuView.icon(Material.WRITABLE_BOOK, plugin.messages().text("editor.lore"), plugin.messages().text("editor.clear-lore")), click -> {
                if (click == ClickType.RIGHT) {
                    updateItem(entry, page, item -> MenuView.editMeta(item, meta -> meta.setLore(null)));
                } else {
                    textInput(plugin.messages().text("editor.lore-title"), value -> updateItem(entry, page,
                            item -> MenuView.editMeta(item, meta -> {
                                List<String> previous = meta.getLore();
                                var lore = previous == null ? new ArrayList<String>() : new ArrayList<>(previous);
                                lore.add(MenuView.colorize(value));
                                meta.setLore(lore);
                            })), () -> itemOptions(entry, page));
                }
            });
        }
        view.put(16, MenuView.icon(Material.BARRIER, plugin.messages().text("editor.remove")), click -> {
            if (AdminMenus.canEditContents(player)) {
                draft.remove(entry.row());
                show(page);
            }
        });
        view.put(49, MenuView.icon(Material.COMPASS, plugin.messages().text("navigation.back")), click -> show(page));
        view.footer(MenuSettings.read(plugin).footer());
        view.show(player);
    }

    private void textInput(String title, Consumer<String> apply, Runnable cancel) {
        AnvilTextInput.show(plugin, player, title, "", () -> AdminMenus.canEditContents(player), apply, cancel);
    }

    private void updateItem(EditableItem entry, int page, Consumer<ItemStack> change) {
        var item = entry.icon().clone();
        try {
            change.accept(item);
            draft.replace(entry.row(), item);
            var updated = draft.items().stream().filter(candidate -> candidate.row() == entry.row()).findFirst().orElseThrow();
            itemOptions(updated, page);
        } catch (Exception | LinkageError exception) {
            report(exception);
        }
    }

    private void editNextTick(InventoryView view, Runnable edit) {
        var top = InventoryViews.topInventory(view);
        PlatformScheduler.runEntity(plugin, player, () -> {
            if (player.isOnline() && AdminMenus.canEditContents(player)
                    && top != null && top.equals(InventoryViews.topInventory(player.getOpenInventory()))) {
                edit.run();
            }
        });
    }

    private void save() {
        if (!AdminMenus.canEditContents(player) || !draft.changed()) {
            return;
        }
        boolean switchLayout = draft.slotsChanged();
        try {
            draft.save();
            player.sendMessage(MenuView.colorize(plugin.messages().text("editor.saved")));
        } catch (Exception | LinkageError exception) {
            report(exception);
            return;
        }
        if (switchLayout) {
            ensureInventoryLayout();
        }
        back.run();
    }

    private void ensureInventoryLayout() {
        var settings = MenuSettings.read(plugin);
        if (styles.get(kit).layout(settings) == PreviewLayout.INVENTORY) {
            return;
        }
        try {
            styles.update(kit, section -> section.set("layout", PreviewLayout.INVENTORY.name()));
        } catch (Exception exception) {
            plugin.getLogger().log(Level.WARNING, "Could not switch preview layout to INVENTORY for " + kit.id(), exception);
            player.sendMessage(MenuView.colorize(plugin.messages().text("admin.save-failed")));
        }
    }

    private void report(Throwable exception) {
        plugin.getLogger().log(Level.WARNING, "Could not edit EssentialsX kit " + kit.name(), exception);
        player.sendMessage(MenuView.colorize(plugin.messages().text("editor.failed")));
    }
}
