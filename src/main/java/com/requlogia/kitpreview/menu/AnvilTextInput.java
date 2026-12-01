package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class AnvilTextInput {
    private static final Map<Inventory, AnvilSession> ANVIL_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, ChatSession> CHAT_SESSIONS = new ConcurrentHashMap<>();
    private static final AnvilBridge ANVIL_BRIDGE = AnvilBridge.create();

    private AnvilTextInput() {
    }

    public static Listener listener(KitPreviewPlugin plugin) {
        return new InputListener(plugin);
    }

    static boolean isSessionInventory(Inventory inventory) {
        return inventory != null && ANVIL_SESSIONS.containsKey(inventory);
    }

    static void show(KitPreviewPlugin plugin, Player player, String title, String initial,
                     BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        if (!allowed.getAsBoolean()) {
            return;
        }
        if (ANVIL_BRIDGE != null && tryOpenAnvil(plugin, player, title, initial, allowed, apply, cancel)) {
            return;
        }
        openChatPrompt(plugin, player, title, initial, allowed, apply, cancel);
    }

    private static boolean tryOpenAnvil(KitPreviewPlugin plugin, Player player, String title, String initial,
                                        BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        try {
            InventoryView view = ANVIL_BRIDGE.open(player, MenuView.colorize(title));
            Inventory top = InventoryViews.topInventory(view);
            if (top == null) {
                return false;
            }
            ItemStack paper = new ItemStack(Material.PAPER);
            if (initial != null && !initial.isBlank()) {
                MenuView.editMeta(paper, meta -> meta.setDisplayName(initial));
            }
            ItemStack back = MenuView.icon(Material.COMPASS, plugin.messages().text("navigation.back"));
            ItemStack applyItem = MenuView.icon(Material.LIME_DYE, plugin.messages().text("editor.apply"));
            top.setItem(0, paper);
            top.setItem(1, back);
            top.setItem(2, applyItem);
            ANVIL_BRIDGE.setRepairCost(view, 0);
            ANVIL_SESSIONS.put(top, new AnvilSession(view, allowed, apply, cancel, applyItem));
            ANVIL_BRIDGE.show(player, view);
            return true;
        } catch (RuntimeException | LinkageError exception) {
            return false;
        }
    }

    private static void openChatPrompt(KitPreviewPlugin plugin, Player player, String title, String initial,
                                       BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        CHAT_SESSIONS.put(player.getUniqueId(), new ChatSession(allowed, apply, cancel));
        player.closeInventory();
        player.sendMessage(MenuView.colorize(plugin.messages().text("editor.chat-prompt", title)));
        if (initial != null && !initial.isBlank()) {
            player.sendMessage(MenuView.colorize(plugin.messages().text("editor.chat-current", initial)));
        }
    }

    private static void runNextTick(KitPreviewPlugin plugin, Player player, Inventory top,
                                    BooleanSupplier allowed, Runnable action) {
        PlatformScheduler.runEntity(plugin, player, () -> {
            if (player.isOnline() && allowed.getAsBoolean()
                    && top.equals(InventoryViews.topInventory(player.getOpenInventory()))) {
                action.run();
            }
        });
    }

    private record AnvilSession(InventoryView view, BooleanSupplier allowed,
                                Consumer<String> apply, Runnable cancel, ItemStack applyItem) {
    }

    private record ChatSession(BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
    }

    private static final class InputListener implements Listener {
        private final KitPreviewPlugin plugin;

        private InputListener(KitPreviewPlugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler(ignoreCancelled = false)
        public void onPrepareAnvil(PrepareAnvilEvent event) {
            AnvilSession session = ANVIL_SESSIONS.get(event.getInventory());
            if (session == null || ANVIL_BRIDGE == null) {
                return;
            }
            event.setResult(session.applyItem().clone());
            ANVIL_BRIDGE.setRepairCost(session.view(), 0);
        }

        @EventHandler(ignoreCancelled = false)
        public void onClick(InventoryClickEvent event) {
            AnvilSession session = ANVIL_SESSIONS.get(event.getInventory());
            if (session == null) {
                return;
            }
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)
                    || event.getClick() != ClickType.LEFT
                    || (event.getCursor() != null && !event.getCursor().getType().isAir())) {
                return;
            }
            int slot = event.getRawSlot();
            if (slot == 1) {
                runNextTick(plugin, player, event.getInventory(), session.allowed(), session.cancel());
            } else if (slot == 2 && ANVIL_BRIDGE != null) {
                String value = ANVIL_BRIDGE.renameText(session.view());
                if (value != null && !value.isBlank()) {
                    runNextTick(plugin, player, event.getInventory(), session.allowed(),
                            () -> session.apply().accept(value));
                }
            }
        }

        @EventHandler(ignoreCancelled = false)
        public void onDrag(InventoryDragEvent event) {
            if (ANVIL_SESSIONS.containsKey(event.getInventory())) {
                event.setCancelled(true);
            }
        }

        @EventHandler
        public void onClose(InventoryCloseEvent event) {
            ANVIL_SESSIONS.remove(event.getInventory());
        }

        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
        public void onChat(AsyncPlayerChatEvent event) {
            ChatSession session = CHAT_SESSIONS.remove(event.getPlayer().getUniqueId());
            if (session == null) {
                return;
            }
            event.setCancelled(true);
            String message = event.getMessage().trim();
            Player player = event.getPlayer();
            PlatformScheduler.runEntity(plugin, player, () -> {
                if (!player.isOnline() || !session.allowed().getAsBoolean()) {
                    return;
                }
                if (message.isBlank() || message.equalsIgnoreCase("cancel") || message.equalsIgnoreCase("iptal")) {
                    session.cancel().run();
                } else {
                    session.apply().accept(message);
                }
            });
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent event) {
            CHAT_SESSIONS.remove(event.getPlayer().getUniqueId());
        }
    }

    private static final class AnvilBridge {
        private final Object anvilMenuType;
        private final Method createString;
        private final Method builderMethod;
        private final Method checkReachableMethod;
        private final Method titleStringMethod;
        private final Method titleComponentMethod;
        private final Method legacySectionDeserializer;
        private final Method buildMethod;
        private final Method openInventoryView;
        private final Method getRenameText;
        private final Method setRepairCost;

        private AnvilBridge(Object anvilMenuType, Method createString, Method builderMethod,
                            Method checkReachableMethod, Method titleStringMethod, Method titleComponentMethod,
                            Method legacySectionDeserializer, Method buildMethod, Method openInventoryView,
                            Method getRenameText, Method setRepairCost) {
            this.anvilMenuType = anvilMenuType;
            this.createString = createString;
            this.builderMethod = builderMethod;
            this.checkReachableMethod = checkReachableMethod;
            this.titleStringMethod = titleStringMethod;
            this.titleComponentMethod = titleComponentMethod;
            this.legacySectionDeserializer = legacySectionDeserializer;
            this.buildMethod = buildMethod;
            this.openInventoryView = openInventoryView;
            this.getRenameText = getRenameText;
            this.setRepairCost = setRepairCost;
        }

        static AnvilBridge create() {
            try {
                Class<?> menuTypeClass = Class.forName("org.bukkit.inventory.MenuType");
                Class<?> anvilViewClass = Class.forName("org.bukkit.inventory.view.AnvilView");
                Object anvil = menuTypeClass.getField("ANVIL").get(null);
                Class<?> typedClass = anvil.getClass();
                Method createString = findMethod(typedClass, "create", HumanEntity.class, String.class);
                Method builderMethod = findMethod(typedClass, "builder");
                Method checkReachable = null;
                Method titleString = null;
                Method titleComponent = null;
                Method buildMethod = null;
                if (builderMethod != null) {
                    Class<?> builderInterface = Class.forName("org.bukkit.inventory.view.builder.InventoryViewBuilder");
                    Class<?> locationBuilderInterface = Class.forName("org.bukkit.inventory.view.builder.LocationInventoryViewBuilder");
                    checkReachable = findMethod(locationBuilderInterface, "checkReachable", boolean.class);
                    titleString = findMethod(builderInterface, "title", String.class);
                    buildMethod = findMethod(builderInterface, "build", HumanEntity.class);
                    try {
                        Class<?> componentClass = Class.forName("net.kyori.adventure.text.Component");
                        titleComponent = findMethod(builderInterface, "title", componentClass);
                    } catch (ClassNotFoundException ignored) {
                        // Spigot servers do not include Adventure.
                    }
                }
                Method legacyDeserializer = findLegacySectionDeserialize();
                Method openView = HumanEntity.class.getMethod("openInventory", InventoryView.class);
                Method getRenameText = anvilViewClass.getMethod("getRenameText");
                Method setRepairCost = anvilViewClass.getMethod("setRepairCost", int.class);
                return new AnvilBridge(anvil, createString, builderMethod, checkReachable, titleString,
                        titleComponent, legacyDeserializer, buildMethod, openView, getRenameText, setRepairCost);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }

        InventoryView open(Player player, String title) {
            try {
                if (builderMethod != null && buildMethod != null) {
                    Object builder = builderMethod.invoke(anvilMenuType);
                    if (checkReachableMethod != null) {
                        builder = checkReachableMethod.invoke(builder, false);
                    }
                    if (titleStringMethod != null) {
                        builder = titleStringMethod.invoke(builder, title);
                        return (InventoryView) buildMethod.invoke(builder, player);
                    }
                    if (titleComponentMethod != null && legacySectionDeserializer != null) {
                        Object serializer = findLegacySectionSerializer();
                        if (serializer != null) {
                            Object component = legacySectionDeserializer.invoke(serializer, title);
                            builder = titleComponentMethod.invoke(builder, component);
                            return (InventoryView) buildMethod.invoke(builder, player);
                        }
                    }
                }
                if (createString != null) {
                    return (InventoryView) createString.invoke(anvilMenuType, player, title);
                }
                throw new IllegalStateException("No compatible Anvil builder method available");
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Could not build AnvilView", exception);
            }
        }

        void show(Player player, InventoryView view) {
            try {
                openInventoryView.invoke(player, view);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Could not open AnvilView", exception);
            }
        }

        String renameText(InventoryView view) {
            try {
                return (String) getRenameText.invoke(view);
            } catch (ReflectiveOperationException exception) {
                return "";
            }
        }

        void setRepairCost(InventoryView view, int cost) {
            try {
                setRepairCost.invoke(view, cost);
            } catch (ReflectiveOperationException ignored) {
                // Ignore if view rejects cost updates before opening.
            }
        }

        private static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
            try {
                return owner.getMethod(name, parameters);
            } catch (NoSuchMethodException ignored) {
                return null;
            }
        }

        private static Method findLegacySectionDeserialize() {
            try {
                Class<?> cls = Class.forName("net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer");
                return cls.getMethod("deserialize", String.class);
            } catch (ReflectiveOperationException ignored) {
                return null;
            }
        }

        private static Object findLegacySectionSerializer() {
            try {
                Class<?> cls = Class.forName("net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer");
                return cls.getMethod("legacySection").invoke(null);
            } catch (ReflectiveOperationException ignored) {
                return null;
            }
        }
    }
}
