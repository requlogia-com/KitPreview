package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.PlatformScheduler;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class MenuView implements InventoryHolder {
    static final int FULL_SIZE = 54;
    private static final Pattern HEX_COLOR = Pattern.compile("&#([0-9a-fA-F]{6})");
    private final Inventory inventory;
    private final Consumer<ClickType>[] actions;
    private final boolean[] occupied;
    private Runnable controls;
    private Consumer<InventoryClickEvent> clickHandler;
    private Consumer<InventoryDragEvent> dragHandler;
    private Consumer<InventoryCloseEvent> closeHandler;

    MenuView(Plugin plugin, String title) {
        this(plugin, title, FULL_SIZE);
    }

    @SuppressWarnings("unchecked")
    MenuView(Plugin plugin, String title, int size) {
        inventory = plugin.getServer().createInventory(this, size, colorize(title));
        actions = new Consumer[size];
        occupied = new boolean[size];
    }

    public static Listener listener(Plugin plugin) {
        return new MenuListener(plugin);
    }

    public static void closeAll(Plugin plugin, boolean shuttingDown) {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (shuttingDown) {
                if (PlatformScheduler.isOwnedByCurrentThread(player)) {
                    closeIfOpen(plugin, player);
                }
            } else {
                PlatformScheduler.runEntityOrNow(plugin, player, () -> {
                    if (player.isOnline()) {
                        closeIfOpen(plugin, player);
                    }
                });
            }
        }
    }

    private static void closeIfOpen(Plugin plugin, Player player) {
        InventoryView view = player.getOpenInventory();
        Inventory top = InventoryViews.topInventory(view);
        if (top != null && (AnvilTextInput.clearSession(top) || top.getHolder() instanceof MenuView)) {
            EssentialsEditorMenu.clearCursor(plugin, view);
            player.closeInventory();
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    void put(int slot, ItemStack item) {
        put(slot, item, null);
    }

    void editClicks(Consumer<InventoryClickEvent> click, Consumer<InventoryDragEvent> drag,
                    Consumer<InventoryCloseEvent> close) {
        this.clickHandler = click;
        this.dragHandler = drag;
        this.closeHandler = close;
    }

    void openControlsOnShiftRight(Runnable controls) {
        this.controls = controls;
    }

    private Runnable clickAction(int slot, ClickType click) {
        if (slot < 0 || slot >= actions.length) {
            return null;
        }
        if (click == ClickType.SHIFT_RIGHT) {
            return controls;
        }
        Consumer<ClickType> action = actions[slot];
        return action != null && (click == ClickType.LEFT || click == ClickType.RIGHT)
                ? () -> action.accept(click) : null;
    }

    void put(int slot, ItemStack item, Consumer<ClickType> action) {
        occupied[slot] = true;
        actions[slot] = action;
        inventory.setItem(slot, item);
    }

    void footer(ItemStack item) {
        if (!Materials.isAir(item)) {
            for (int slot = 45; slot < occupied.length; slot++) {
                if (!occupied[slot]) {
                    put(slot, label(item.clone(), " "));
                }
            }
        }
    }

    void show(Player player) {
        player.openInventory(inventory);
    }

    boolean isOpenFor(HumanEntity player) {
        Inventory top = InventoryViews.topInventory(player.getOpenInventory());
        return inventory.equals(top);
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static int pageCount(int totalItems, int pageSize) {
        if (totalItems <= 0) {
            return 1;
        }
        return (totalItems + pageSize - 1) / pageSize;
    }

    static ItemStack single(ItemStack item) {
        ItemStack copy = item.clone();
        copy.setAmount(1);
        return copy;
    }

    static void editMeta(ItemStack item, Consumer<ItemMeta> edit) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            edit.accept(meta);
            item.setItemMeta(meta);
        }
    }

    static ItemStack icon(Material material, String title, String... lore) {
        return label(new ItemStack(material), title, lore);
    }

    static ItemStack icon(ItemStack base, String title, String... lore) {
        return label(base.clone(), title, lore);
    }

    static ItemStack label(ItemStack item, String title, String... lore) {
        editMeta(item, meta -> {
            meta.setDisplayName(colorize(title));
            meta.setLore(Arrays.stream(lore).map(MenuView::colorize).collect(Collectors.toList()));
        });
        return item;
    }

    public static String colorize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String normalized = value.replace('\u00a7', '&');
        Matcher matcher = HEX_COLOR.matcher(normalized);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("\u00a7x");
            for (int index = 0; index < hex.length(); index++) {
                replacement.append('\u00a7').append(hex.charAt(index));
            }
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(buffer);
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    private static final class MenuListener implements Listener {
        private final Plugin plugin;

        private MenuListener(Plugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler(ignoreCancelled = false)
        public void onClick(InventoryClickEvent event) {
            if (!(event.getInventory().getHolder() instanceof MenuView)) {
                return;
            }
            MenuView menu = (MenuView) event.getInventory().getHolder();
            Runnable action = menu.clickAction(event.getRawSlot(), event.getClick());
            if (action == null || !Materials.isAir(event.getCursor())) {
                if (menu.clickHandler != null) {
                    menu.clickHandler.accept(event);
                } else {
                    event.setCancelled(true);
                }
                return;
            }
            if (event.isCancelled()) {
                return;
            }
            event.setCancelled(true);
            HumanEntity viewer = event.getWhoClicked();
            PlatformScheduler.runEntity(plugin, viewer, () -> {
                if (menu.isOpenFor(viewer)) {
                    action.run();
                }
            });
        }

        @EventHandler(ignoreCancelled = false)
        public void onDrag(InventoryDragEvent event) {
            if (!(event.getInventory().getHolder() instanceof MenuView)) {
                return;
            }
            MenuView menu = (MenuView) event.getInventory().getHolder();
            if (menu.dragHandler != null) {
                menu.dragHandler.accept(event);
            } else {
                event.setCancelled(true);
            }
        }

        @EventHandler
        public void onClose(InventoryCloseEvent event) {
            if (event.getInventory().getHolder() instanceof MenuView) {
                MenuView menu = (MenuView) event.getInventory().getHolder();
                if (menu.closeHandler != null) {
                    menu.closeHandler.accept(event);
                }
            }
        }
    }
}
