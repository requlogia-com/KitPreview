package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.provider.EssentialsKitEditor;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

final class EssentialsEditorMenu {
    private final JavaPlugin plugin;
    private final Player player;
    private final EssentialsKitEditor draft;
    private final String name;
    private final Runnable back;

    EssentialsEditorMenu(JavaPlugin plugin, Player player, EssentialsKitEditor draft, String name, Runnable back) {
        this.plugin = plugin;
        this.player = player;
        this.draft = draft;
        this.name = name;
        this.back = back;
    }

    void show(int requestedPage) {
        if (!AdminMenus.canEditContents(player)) {
            return;
        }
        var items = draft.items();
        int count = Math.max(1, Math.ceilDiv(items.size(), 45));
        int page = Math.clamp(requestedPage, 0, count - 1);
        var view = new MenuView(plugin, "&8Edit items &7| &f" + name);
        int start = page * 45;
        for (int index = start; index < Math.min(start + 45, items.size()); index++) {
            var entry = items.get(index);
            ItemStack icon = entry.icon() == null ? MenuView.icon(Material.BARRIER, "&cUnreadable item") : entry.icon().clone();
            icon.editMeta(meta -> {
                List<Component> currentLore = meta.lore();
                var lore = currentLore == null ? new ArrayList<Component>() : new ArrayList<>(currentLore);
                if (entry.inventorySlot() >= 0) {
                    lore.add(MenuView.text("&7Inventory slot: " + entry.inventorySlot()));
                }
                lore.add(MenuView.text("&eLeft-click: edit item"));
                lore.add(MenuView.text("&eRight-click: remove from draft"));
                meta.lore(lore);
            });
            view.put(index - start, icon, click -> editItem(entry.row(), page, click));
        }
        if (items.isEmpty()) {
            view.put(22, MenuView.icon(Material.PAPER, "&7No kit items"));
        }
        view.put(46, MenuView.icon(Material.HOPPER, "&eAdd held stack"), click ->
                editWithHeld(draft::add, Math.max(page, items.size() / 45)));
        view.put(49, MenuView.icon(Material.COMPASS, "&eBack", "&7Discards changes in this draft"), click -> back.run());
        view.put(52, MenuView.icon(draft.changed() ? Material.EMERALD : Material.GRAY_DYE,
                draft.changed() ? "&aSave kit items" : "&7No changes to save"), click -> save());
        PreviewMenus.controls(view, page, count, this::show);
        view.footer(MenuSettings.read(plugin.getConfig()).footer());
        view.show(player);
    }

    private void editItem(int row, int page, ClickType click) {
        if (!AdminMenus.canEditContents(player)) {
            return;
        }
        if (click == ClickType.RIGHT) {
            draft.remove(row);
            show(page);
        } else {
            itemOptions(row, page);
        }
    }

    private void itemOptions(int row, int page) {
        if (!AdminMenus.canEditContents(player)) return;
        var entry = draft.items().stream().filter(item -> item.row() == row).findFirst().orElse(null);
        if (entry == null) return;
        var view = new MenuView(plugin, "&8Edit item");
        view.put(10, MenuView.icon(Material.HOPPER, "&eSet inventory slot", "&7Current: " + entry.inventorySlot()),
                click -> input(row, page, "slot"));
        if (entry.icon() != null) {
            view.put(12, MenuView.icon(Material.NAME_TAG, "&eSet item name", "&7Type clear to remove"),
                    click -> input(row, page, "name"));
            view.put(14, MenuView.icon(Material.WRITABLE_BOOK, "&eSet lore", "&7Separate lines with |", "&7Type clear to remove"),
                    click -> input(row, page, "lore"));
        }
        view.put(16, MenuView.icon(Material.CHEST, "&eReplace with held stack"),
                click -> editWithHeld(item -> draft.replace(row, item), page));
        view.put(49, MenuView.icon(Material.COMPASS, "&eBack"), click -> show(page));
        view.footer(MenuSettings.read(plugin.getConfig()).footer());
        view.show(player);
    }

    @SuppressWarnings("deprecation")
    private void input(int row, int page, String field) {
        player.closeInventory();
        player.sendMessage(field.equals("slot") ? "Enter an inventory slot from 0 to 40, or cancel."
                : "Enter the " + field + " in chat. Use & color codes, | for lore lines, or cancel.");
        Listener listener = new Listener() {
            @EventHandler
            public void chat(AsyncPlayerChatEvent event) {
                if (!event.getPlayer().getUniqueId().equals(player.getUniqueId())) return;
                event.setCancelled(true);
                HandlerList.unregisterAll(this);
                String input = event.getMessage();
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline() || !AdminMenus.canEditContents(player)) return;
                    try {
                        if (!input.equalsIgnoreCase("cancel")) {
                            if (field.equals("slot")) {
                                draft.setSlot(row, Integer.parseInt(input));
                            } else {
                                var entry = draft.items().stream().filter(item -> item.row() == row).findFirst().orElseThrow();
                                var item = entry.icon().clone();
                                item.editMeta(meta -> {
                                    if (field.equals("name")) {
                                        meta.displayName(input.equalsIgnoreCase("clear") ? null : MenuView.text(input));
                                    } else {
                                        meta.lore(input.equalsIgnoreCase("clear") ? null : java.util.Arrays.stream(input.split("\\|", -1)).map(MenuView::text).toList());
                                    }
                                });
                                draft.setItem(row, item);
                            }
                        }
                    } catch (Exception exception) {
                        player.sendMessage("Could not update the item. Check the slot and try again.");
                    }
                    show(page);
                });
            }
            @EventHandler
            public void quit(PlayerQuitEvent event) {
                if (event.getPlayer().getUniqueId().equals(player.getUniqueId())) HandlerList.unregisterAll(this);
            }
        };
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }

    private void editWithHeld(ItemEdit edit, int page) {
        if (!AdminMenus.canEditContents(player)) {
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getType().isAir()) {
            player.sendMessage("Hold the item stack you want to copy into the kit.");
            return;
        }
        try {
            edit.apply(held);
            show(page);
        } catch (Exception | LinkageError exception) {
            report(exception);
        }
    }

    private void save() {
        if (!AdminMenus.canEditContents(player) || !draft.changed()) {
            return;
        }
        try {
            draft.save();
            player.sendMessage("EssentialsX kit items saved.");
            back.run();
        } catch (Exception | LinkageError exception) {
            report(exception);
        }
    }

    private void report(Throwable exception) {
        plugin.getLogger().log(Level.WARNING, "Could not edit EssentialsX kit " + name, exception);
        player.sendMessage(exception instanceof IOException ? exception.getMessage()
                : "The kit edit failed. Check the server log.");
    }

    @FunctionalInterface
    private interface ItemEdit {
        void apply(ItemStack item) throws Exception;
    }
}
