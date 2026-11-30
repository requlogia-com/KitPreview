package com.requlogia.kitpreview.menu;

import com.github.stefvanschie.inventoryframework.adventuresupport.ComponentHolder;
import com.github.stefvanschie.inventoryframework.gui.GuiItem;
import com.github.stefvanschie.inventoryframework.gui.type.AnvilGui;
import com.github.stefvanschie.inventoryframework.pane.StaticPane;
import com.github.stefvanschie.inventoryframework.pane.util.Slot;
import com.requlogia.kitpreview.KitPreviewPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class AnvilTextInput {
    private AnvilTextInput() {
    }

    static void show(KitPreviewPlugin plugin, Player player, String title, String initial,
                     BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        if (!allowed.getAsBoolean()) {
            return;
        }
        var gui = new AnvilGui(ComponentHolder.of(MenuView.text(title)), plugin);
        gui.setCost((short) 0);
        gui.setOnGlobalClick(event -> event.setCancelled(true));
        gui.setOnOutsideClick(event -> event.setCancelled(true));
        gui.setOnGlobalDrag(event -> event.setCancelled(true));

        var paper = new ItemStack(Material.PAPER);
        if (!initial.isBlank()) {
            paper.editMeta(meta -> meta.displayName(Component.text(initial)));
        }
        var origin = Slot.fromIndex(0);
        gui.getFirstItemComponent().addPane(origin, oneItem(new GuiItem(paper, plugin)));
        gui.getResultComponent().addPane(origin, oneItem(new GuiItem(
                MenuView.icon(Material.LIME_DYE, plugin.messages().text("editor.apply")), event -> {
                    String value = gui.getRenameText();
                    if (value != null && !value.isBlank()) {
                        afterClick(plugin, player, allowed, event, () -> apply.accept(value));
                    }
                }, plugin)));
        gui.getSecondItemComponent().addPane(origin, oneItem(new GuiItem(
                MenuView.icon(Material.COMPASS, plugin.messages().text("navigation.back")),
                event -> afterClick(plugin, player, allowed, event, cancel), plugin)));
        gui.show(player);
    }

    private static StaticPane oneItem(GuiItem item) {
        var pane = new StaticPane(1, 1);
        pane.addItem(item, Slot.fromIndex(0));
        return pane;
    }

    private static void afterClick(KitPreviewPlugin plugin, Player player, BooleanSupplier allowed,
                                   InventoryClickEvent event, Runnable action) {
        if (event.getClick() != ClickType.LEFT || !event.getCursor().getType().isAir()) {
            return;
        }
        var top = event.getView().getTopInventory();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && allowed.getAsBoolean() && player.getOpenInventory().getTopInventory().equals(top)) {
                action.run();
            }
        });
    }
}
