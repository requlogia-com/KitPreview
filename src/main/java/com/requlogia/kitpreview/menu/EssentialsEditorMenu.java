package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.PlatformScheduler;
import com.requlogia.kitpreview.config.Messages;
import com.requlogia.kitpreview.provider.EssentialsKitEditor;
import com.requlogia.kitpreview.provider.EssentialsKitEditor.EditableItem;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.stream.Collectors;

final class EssentialsEditorMenu {
    private final KitPreviewPlugin plugin;
    private final Player player;
    private final EssentialsKitEditor draft;
    private final KitSummary kit;
    private final PreviewStyles styles;
    private final Runnable back;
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
    }

    void open() {
        show(0, true);
    }

    private void show(int requestedPage) {
        show(requestedPage, false);
    }

    private void show(int requestedPage, boolean announce) {
        if (!AdminMenus.canEditContents(player)) {
            return;
        }
        List<EditableItem> items = draft.items();
        List<List<PreviewLayout.Placement>> pages = PreviewLayout.INVENTORY.place(
                items.stream().map(EditableItem::inventorySlot).collect(Collectors.toList()),
                MenuSettings.CONTENT_SLOTS);
        int page = MenuView.clamp(requestedPage, 0, pages.size() - 1);
        MenuView view = new MenuView(plugin, plugin.messages().text("editor.title", kit.name()));
        EditableItem[] rows = new EditableItem[MenuSettings.CONTENT_SLOTS.size()];
        int selectedSlot = -1;
        for (PreviewLayout.Placement placement : pages.get(page)) {
            EditableItem entry = items.get(placement.item());
            int slot = placement.menuSlot();
            rows[slot] = entry;
            view.put(slot, editorIcon(entry));
            if (picked != null && picked.row() == entry.row()) {
                selectedSlot = slot;
            }
        }
        Runnable controls = () -> showControls(page, pages.size());
        view.openControlsOnShiftRight(controls);
        view.editClicks(event -> click(event, rows, page, controls), event -> drag(event, rows, page),
                event -> clearCursor(plugin, event.getView()));
        view.show(player);
        if (!view.isOpenFor(player)) {
            return;
        }
        if (announce) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("editor.controls-hint")));
        }
        if (picked != null) {
            ItemStack cursor = MenuView.single(editorIcon(picked));
            EditorCursorTag.mark(plugin, cursor);
            if (EditorCursorTag.isMarked(plugin, cursor)) {
                if (selectedSlot >= 0) {
                    view.getInventory().clear(selectedSlot);
                }
                player.setItemOnCursor(cursor);
            }
        }
    }

    private void showControls(int page, int count) {
        if (!AdminMenus.canEditContents(player)) {
            return;
        }
        Messages messages = plugin.messages();
        MenuView view = new MenuView(plugin, messages.text("editor.controls-title"), 27);
        view.put(4, MenuView.icon(Material.BOOK, messages.text("editor.help"), messages.text("editor.help-move"),
                messages.text("editor.help-details"), messages.text("editor.help-copy")));
        boolean changed = draft.changed();
        ItemStack saveIcon = changed ? new ItemStack(Material.EMERALD) : Materials.stack("GRAY_DYE");
        view.put(10, MenuView.icon(saveIcon, messages.text(changed ? "editor.save" : "editor.no-changes")), click -> save());
        view.put(13, MenuView.icon(Material.CHEST, messages.text("navigation.resume")), click -> show(page));
        view.put(16, MenuView.icon(Material.COMPASS, messages.text("navigation.back"), messages.text("editor.discard")), click -> back.run());
        PreviewMenus.controls(view, messages, page, count, this::show, 18);
        view.show(player);
        if (view.isOpenFor(player)) {
            picked = null;
        }
    }

    private void click(InventoryClickEvent event, EditableItem[] rows, int page, Runnable controls) {
        int slot = event.getRawSlot();
        if (EditorCursorTag.isMarked(plugin, event.getCursor())) {
            boolean wasCancelled = event.isCancelled();
            event.setCancelled(true);
            if (wasCancelled || slot < 0 || slot >= rows.length) {
                return;
            }
            if (event.getClick() == ClickType.LEFT && page == 0) {
                editNextTick(event.getView(), () -> place(rows, slot, page));
            } else if (event.getClick() == ClickType.SHIFT_RIGHT) {
                editNextTick(event.getView(), controls);
            } else if (event.getClick() == ClickType.RIGHT) {
                editNextTick(event.getView(), () -> {
                    picked = null;
                    show(page);
                });
            }
            return;
        }
        if (slot >= rows.length) {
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
        ItemStack cursor = event.getCursor();
        if (!Materials.isAir(cursor)) {
            if (page == 0) {
                ItemStack stack = click == ClickType.RIGHT ? MenuView.single(cursor) : cursor.clone();
                editNextTick(event.getView(), () -> copy(stack, slot, rows));
            }
        } else if (click == ClickType.RIGHT && rows[slot] != null) {
            editNextTick(event.getView(), () -> itemOptions(rows[slot], page));
        } else if (click == ClickType.LEFT) {
            editNextTick(event.getView(), () -> place(rows, slot, page));
        }
    }

    private void drag(InventoryDragEvent event, EditableItem[] rows, int page) {
        List<Integer> destinations = event.getRawSlots().stream().filter(slot -> slot < rows.length).collect(Collectors.toList());
        if (EditorCursorTag.isMarked(plugin, event.getOldCursor())) {
            boolean wasCancelled = event.isCancelled();
            event.setCancelled(true);
            if (!wasCancelled && page == 0 && event.getRawSlots().size() == 1 && destinations.size() == 1) {
                int targetSlot = destinations.get(0);
                editNextTick(event.getView(), () -> place(rows, targetSlot, page));
            }
            return;
        }
        if (destinations.isEmpty()) {
            return;
        }
        boolean wasCancelled = event.isCancelled();
        event.setCancelled(true);
        if (!wasCancelled && page == 0 && destinations.size() == 1) {
            int slot = destinations.get(0);
            ItemStack stack = event.getNewItems().get(slot).clone();
            editNextTick(event.getView(), () -> copy(stack, slot, rows));
        }
    }

    static void clearCursor(Plugin plugin, InventoryView view) {
        if (EditorCursorTag.isMarked(plugin, InventoryViews.cursor(view))) {
            InventoryViews.setCursor(view, null);
        }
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
        if (page == 0) {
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
        for (int slot = 0; slot < rows.length; slot++) {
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
        MenuView view = new MenuView(plugin, plugin.messages().text("editor.item-title"));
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
            view.put(14, MenuView.icon(Materials.stack("WRITABLE_BOOK"), plugin.messages().text("editor.lore"), plugin.messages().text("editor.clear-lore")), click -> {
                if (click == ClickType.RIGHT) {
                    updateItem(entry, page, item -> MenuView.editMeta(item, meta -> meta.setLore(null)));
                } else {
                    textInput(plugin.messages().text("editor.lore-title"), value -> updateItem(entry, page,
                            item -> MenuView.editMeta(item, meta -> {
                                List<String> previous = meta.getLore();
                                List<String> lore = previous == null ? new ArrayList<>() : new ArrayList<>(previous);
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
        ItemStack item = entry.icon().clone();
        try {
            change.accept(item);
            draft.replace(entry.row(), item);
            EditableItem updated = draft.items().stream()
                    .filter(candidate -> candidate.row() == entry.row())
                    .findFirst().orElseThrow(IllegalStateException::new);
            itemOptions(updated, page);
        } catch (Exception | LinkageError exception) {
            report(exception);
        }
    }

    private void editNextTick(InventoryView view, Runnable edit) {
        Inventory top = InventoryViews.topInventory(view);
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
            draft.save(() -> {
                if (switchLayout) {
                    styles.update(kit, section -> section.set("layout", PreviewLayout.INVENTORY.name()));
                }
            });
            player.sendMessage(MenuView.colorize(plugin.messages().text("editor.saved")));
        } catch (Exception | LinkageError exception) {
            report(exception);
            return;
        }
        back.run();
    }

    private void report(Throwable exception) {
        plugin.getLogger().log(Level.WARNING, "Could not edit EssentialsX kit " + kit.name(), exception);
        player.sendMessage(MenuView.colorize(plugin.messages().text("editor.failed")));
    }
}
