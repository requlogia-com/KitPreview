package com.requlogia.kitpreview.menu;

import com.github.stefvanschie.inventoryframework.adventuresupport.ComponentHolder;
import com.github.stefvanschie.inventoryframework.gui.GuiItem;
import com.github.stefvanschie.inventoryframework.gui.type.ChestGui;
import com.github.stefvanschie.inventoryframework.gui.type.util.Gui;
import com.github.stefvanschie.inventoryframework.pane.StaticPane;
import com.github.stefvanschie.inventoryframework.pane.util.Slot;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.function.Consumer;

final class MenuView {
    private final Plugin plugin;
    private final ChestGui gui;
    private final StaticPane contents = new StaticPane(9, 6);
    private final boolean[] occupied = new boolean[54];

    MenuView(Plugin plugin, String title) {
        this.plugin = plugin;
        gui = new ChestGui(6, ComponentHolder.of(text(title)), plugin);
        gui.setOnGlobalClick(event -> event.setCancelled(true));
        gui.setOnOutsideClick(event -> event.setCancelled(true));
        gui.setOnGlobalDrag(event -> event.setCancelled(true));
        gui.addPane(Slot.fromXY(0, 0), contents);
    }

    static void closeAll(Plugin plugin) {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            var view = player.getOpenInventory();
            var top = view.getTopInventory();
            if (top.getHolder(false) instanceof Gui || Gui.getGui(top) != null) {
                EssentialsEditorMenu.clearCursor(plugin, view);
                player.closeInventory();
            }
        }
    }

    void put(int slot, ItemStack item) {
        put(slot, item, null);
    }

    void editClicks(Consumer<InventoryClickEvent> click, Consumer<InventoryDragEvent> drag,
                    Consumer<InventoryCloseEvent> close) {
        gui.setOnGlobalClick(click);
        gui.setOnGlobalDrag(drag);
        gui.setOnClose(close);
    }

    void put(int slot, ItemStack item, Consumer<ClickType> action) {
        occupied[slot] = true;
        var guiItem = action == null ? new GuiItem(item, plugin)
                : new GuiItem(item, event -> actAfterClick(event, action), plugin);
        contents.addItem(guiItem, Slot.fromIndex(slot));
    }

    private void actAfterClick(InventoryClickEvent event, Consumer<ClickType> action) {
        if (!event.getView().getTopInventory().equals(event.getClickedInventory())
                || (event.getCursor() != null && !event.getCursor().getType().isAir())
                || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)) {
            return;
        }
        var viewer = event.getWhoClicked();
        var inventory = event.getView().getTopInventory();
        ClickType click = event.getClick();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (viewer.getOpenInventory().getTopInventory().equals(inventory)) {
                action.accept(click);
            }
        });
    }

    void footer(Material material) {
        if (!material.isAir()) {
            for (int slot = 45; slot < 54; slot++) {
                if (!occupied[slot]) {
                    put(slot, icon(material, " "));
                }
            }
        }
    }

    void show(Player player) {
        gui.show(player);
    }

    boolean isOpenFor(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder(false) == gui;
    }

    static ItemStack icon(Material material, String title, String... lore) {
        return label(new ItemStack(material), title, lore);
    }

    static ItemStack label(ItemStack item, String title, String... lore) {
        item.editMeta(meta -> {
            meta.displayName(text(title));
            meta.lore(Arrays.stream(lore).map(MenuView::text).toList());
        });
        return item;
    }

    static Component text(String value) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(value.replace('\u00a7', '&'))
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
