package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import com.requlogia.kitpreview.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.PluginManager;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class AnvilTextInput {
    private static final Map<Inventory, AnvilSession> ANVIL_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, ChatSession> CHAT_SESSIONS = new ConcurrentHashMap<>();
    private static volatile AnvilBridge anvilBridge;

    private AnvilTextInput() {
    }

    public static void register(KitPreviewPlugin plugin) {
        InputListener listener = new InputListener(plugin);
        PluginManager manager = plugin.getServer().getPluginManager();
        manager.registerEvents(listener, plugin);
        AnvilBridge bridge = bridge();
        if (bridge != null) {
            bridge.registerPrepareEvent(plugin, manager, listener);
        }
    }

    public static void clearChatSessions() {
        CHAT_SESSIONS.clear();
    }

    private static AnvilBridge bridge() {
        AnvilBridge current = anvilBridge;
        if (current == null && org.bukkit.Bukkit.getServer() != null) {
            synchronized (AnvilTextInput.class) {
                current = anvilBridge;
                if (current == null) {
                    current = AnvilBridge.create();
                    anvilBridge = current;
                }
            }
        }
        return current;
    }

    static boolean clearSession(Inventory inventory) {
        if (ANVIL_SESSIONS.remove(inventory) == null) {
            return false;
        }
        // Native anvils return items left in their input slots to the player.
        inventory.clear();
        return true;
    }

    static void show(KitPreviewPlugin plugin, Player player, String title, String initial,
                     BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        show(plugin, player, title, initial, false, allowed, apply, cancel);
    }

    static void show(KitPreviewPlugin plugin, Player player, String title, String initial, boolean allowEmpty,
                     BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        if (!allowed.getAsBoolean()) {
            return;
        }
        AnvilBridge bridge = bridge();
        if (bridge != null && tryOpenAnvil(bridge, plugin, player, title, initial, allowEmpty, allowed, apply, cancel)) {
            return;
        }
        openChatPrompt(plugin, player, title, initial, allowed, apply, cancel);
    }

    private static boolean tryOpenAnvil(AnvilBridge bridge, KitPreviewPlugin plugin, Player player, String title, String initial,
                                        boolean allowEmpty, BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        Inventory top = null;
        AnvilSession session = null;
        boolean opened = false;
        try {
            InventoryView view = bridge.open(player, MenuView.colorize(title));
            top = InventoryViews.topInventory(view);
            if (top == null) {
                return false;
            }
            ItemStack paper = new ItemStack(Material.PAPER);
            if (initial != null && !initial.trim().isEmpty()) {
                MenuView.editMeta(paper, meta -> meta.setDisplayName(initial));
            }
            ItemStack back = MenuView.icon(Material.COMPASS, plugin.messages().text("navigation.back"));
            ItemStack applyItem = MenuView.icon(Materials.stack("LIME_DYE"), plugin.messages().text("editor.apply"));
            session = new AnvilSession(player, view, allowEmpty, allowed, apply, cancel, applyItem);
            ANVIL_SESSIONS.put(top, session);
            top.setItem(0, paper);
            top.setItem(1, back);
            top.setItem(2, applyItem);
            bridge.setRepairCost(view, 0);
            bridge.show(player, view);
            opened = top.equals(InventoryViews.topInventory(player.getOpenInventory()));
            return opened;
        } catch (RuntimeException | LinkageError exception) {
            return false;
        } finally {
            if (!opened && session != null && ANVIL_SESSIONS.remove(top, session)) {
                top.clear();
            }
        }
    }

    private static void openChatPrompt(KitPreviewPlugin plugin, Player player, String title, String initial,
                                       BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
        CHAT_SESSIONS.put(player.getUniqueId(), new ChatSession(allowed, apply, cancel));
        player.closeInventory();
        player.sendMessage(MenuView.colorize(plugin.messages().text("editor.chat-prompt", title)));
        if (initial != null && !initial.trim().isEmpty()) {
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

    private static final class AnvilSession {
        private final Player player;
        private final InventoryView view;
        private final boolean allowEmpty;
        private final BooleanSupplier allowed;
        private final Consumer<String> apply;
        private final Runnable cancel;
        private final ItemStack applyItem;

        private AnvilSession(Player player, InventoryView view, boolean allowEmpty, BooleanSupplier allowed, Consumer<String> apply,
                             Runnable cancel, ItemStack applyItem) {
            this.player = player;
            this.view = view;
            this.allowEmpty = allowEmpty;
            this.allowed = allowed;
            this.apply = apply;
            this.cancel = cancel;
            this.applyItem = applyItem;
        }
    }

    private static final class ChatSession {
        private final AtomicBoolean submitted = new AtomicBoolean();
        private final BooleanSupplier allowed;
        private final Consumer<String> apply;
        private final Runnable cancel;

        private ChatSession(BooleanSupplier allowed, Consumer<String> apply, Runnable cancel) {
            this.allowed = allowed;
            this.apply = apply;
            this.cancel = cancel;
        }
    }

    private static final class InputListener implements Listener {
        private final KitPreviewPlugin plugin;

        private InputListener(KitPreviewPlugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler(ignoreCancelled = false)
        public void onClick(InventoryClickEvent event) {
            AnvilSession session = ANVIL_SESSIONS.get(event.getInventory());
            if (session == null) {
                return;
            }
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player)
                    || event.getClick() != ClickType.LEFT
                    || !Materials.isAir(event.getCursor())) {
                return;
            }
            Player player = (Player) event.getWhoClicked();
            int slot = event.getRawSlot();
            AnvilBridge bridge = bridge();
            if (slot == 1) {
                runNextTick(plugin, player, event.getInventory(), session.allowed, session.cancel);
            } else if (slot == 2 && bridge != null) {
                String value = bridge.renameText(session.view);
                if (value != null && (session.allowEmpty || !value.trim().isEmpty())) {
                    runNextTick(plugin, player, event.getInventory(), session.allowed,
                            () -> session.apply.accept(value));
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
            clearSession(event.getInventory());
        }

        @SuppressWarnings("deprecation")
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
        public void onChat(AsyncPlayerChatEvent event) {
            Player player = event.getPlayer();
            UUID playerId = player.getUniqueId();
            ChatSession session = CHAT_SESSIONS.get(playerId);
            if (session == null || !session.submitted.compareAndSet(false, true)) {
                return;
            }
            event.setCancelled(true);
            String message = event.getMessage().trim();
            PlatformScheduler.runEntity(plugin, player, () -> {
                if (!CHAT_SESSIONS.remove(playerId, session) || !player.isOnline() || !session.allowed.getAsBoolean()) {
                    return;
                }
                if (message.isEmpty() || message.equalsIgnoreCase("cancel") || message.equalsIgnoreCase("iptal")) {
                    session.cancel.run();
                } else {
                    session.apply.accept(message);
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
        private final Class<? extends Event> prepareAnvilEventClass;
        private final Method prepareGetInventory;
        private final Method prepareSetResult;

        private AnvilBridge(Object anvilMenuType, Method createString, Method builderMethod,
                            Method checkReachableMethod, Method titleStringMethod, Method titleComponentMethod,
                            Method legacySectionDeserializer, Method buildMethod, Method openInventoryView,
                            Method getRenameText, Method setRepairCost, Class<? extends Event> prepareAnvilEventClass,
                            Method prepareGetInventory, Method prepareSetResult) {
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
            this.prepareAnvilEventClass = prepareAnvilEventClass;
            this.prepareGetInventory = prepareGetInventory;
            this.prepareSetResult = prepareSetResult;
        }

        @SuppressWarnings("unchecked")
        static AnvilBridge create() {
            try {
                Class<?> menuTypeClass = Class.forName("org.bukkit.inventory.MenuType");
                Class<?> anvilViewClass = Class.forName("org.bukkit.inventory.view.AnvilView");
                Class<? extends Event> prepareClass = (Class<? extends Event>) Class.forName("org.bukkit.event.inventory.PrepareAnvilEvent");
                Object anvil = menuTypeClass.getField("ANVIL").get(null);
                Class<?> typedClass = Class.forName("org.bukkit.inventory.MenuType$Typed");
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
                Method prepareGetInventory = prepareClass.getMethod("getInventory");
                Method prepareSetResult = prepareClass.getMethod("setResult", ItemStack.class);
                return new AnvilBridge(anvil, createString, builderMethod, checkReachable, titleString,
                        titleComponent, legacyDeserializer, buildMethod, openView, getRenameText, setRepairCost,
                        prepareClass, prepareGetInventory, prepareSetResult);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }

        void registerPrepareEvent(KitPreviewPlugin plugin, PluginManager manager, Listener listener) {
            EventExecutor executor = (ignored, event) -> {
                if (!prepareAnvilEventClass.isInstance(event)) {
                    return;
                }
                try {
                    Inventory inventory = (Inventory) prepareGetInventory.invoke(event);
                    AnvilSession session = ANVIL_SESSIONS.get(inventory);
                    if (session == null) {
                        return;
                    }
                    String value = renameText(session.view);
                    ItemStack result = session.applyItem.clone();
                    // The client clears its predicted result on rename. A changed stack makes the server resend it.
                    if (value != null && !value.isEmpty()) {
                        MenuView.editMeta(result, meta -> meta.setLore(Collections.singletonList(value)));
                    }
                    prepareSetResult.invoke(event, result);
                    setRepairCost(session.view, 0);
                    // The native anvil can deny the paper and cancel compass combination after this event.
                    runNextTick(plugin, session.player, inventory, session.allowed, () -> {
                        if (ANVIL_SESSIONS.get(inventory) == session && Objects.equals(value, renameText(session.view))) {
                            inventory.setItem(2, result);
                            setRepairCost(session.view, 0);
                        }
                    });
                } catch (ReflectiveOperationException ignoredEx) {
                    // Ignore incompatible event instances.
                }
            };
            manager.registerEvent(prepareAnvilEventClass, listener, EventPriority.NORMAL, executor, plugin, false);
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
                return null;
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
