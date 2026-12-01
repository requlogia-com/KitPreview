package com.requlogia.kitpreview.menu;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

final class EditorCursorTag {
    private static final String LEGACY_MARKER = "\u00a7k\u00a7e\u00a7d\u00a70\u00a7r";
    private static final PdcBridge PDC = PdcBridge.create();

    private EditorCursorTag() {
    }

    static void mark(Plugin plugin, ItemStack item) {
        if (PDC != null && PDC.mark(plugin, item)) {
            return;
        }
        MenuView.editMeta(item, meta -> {
            List<String> lore = meta.hasLore() && meta.getLore() != null
                    ? new ArrayList<>(meta.getLore()) : new ArrayList<String>();
            if (!lore.contains(LEGACY_MARKER)) {
                lore.add(LEGACY_MARKER);
                meta.setLore(lore);
            }
        });
    }

    static boolean isMarked(Plugin plugin, ItemStack item) {
        if (Materials.isAir(item) || !item.hasItemMeta()) {
            return false;
        }
        if (PDC != null) {
            Boolean tagged = PDC.has(plugin, item);
            if (tagged != null) {
                return tagged;
            }
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasLore() && meta.getLore() != null && meta.getLore().contains(LEGACY_MARKER);
    }

    private static final class PdcBridge {
        private final Constructor<?> namespacedKeyConstructor;
        private final Method getPdc;
        private final Method setPdc;
        private final Method hasPdc;
        private final Object byteType;

        private PdcBridge(Constructor<?> namespacedKeyConstructor, Method getPdc, Method setPdc,
                          Method hasPdc, Object byteType) {
            this.namespacedKeyConstructor = namespacedKeyConstructor;
            this.getPdc = getPdc;
            this.setPdc = setPdc;
            this.hasPdc = hasPdc;
            this.byteType = byteType;
        }

        static PdcBridge create() {
            try {
                Class<?> keyClass = Class.forName("org.bukkit.NamespacedKey");
                Class<?> pdcClass = Class.forName("org.bukkit.persistence.PersistentDataContainer");
                Class<?> typeClass = Class.forName("org.bukkit.persistence.PersistentDataType");
                Constructor<?> keyConstructor = keyClass.getConstructor(Plugin.class, String.class);
                Method getPdc = ItemMeta.class.getMethod("getPersistentDataContainer");
                Method setPdc = pdcClass.getMethod("set", keyClass, typeClass, Object.class);
                Method hasPdc = pdcClass.getMethod("has", keyClass, typeClass);
                Object byteType = typeClass.getField("BYTE").get(null);
                return new PdcBridge(keyConstructor, getPdc, setPdc, hasPdc, byteType);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }

        boolean mark(Plugin plugin, ItemStack item) {
            ItemMeta meta = item.getItemMeta();
            if (meta == null) {
                return false;
            }
            try {
                Object key = namespacedKeyConstructor.newInstance(plugin, "kit-editor-cursor");
                Object pdc = getPdc.invoke(meta);
                setPdc.invoke(pdc, key, byteType, (byte) 1);
                item.setItemMeta(meta);
                return true;
            } catch (ReflectiveOperationException exception) {
                return false;
            }
        }

        Boolean has(Plugin plugin, ItemStack item) {
            ItemMeta meta = item.getItemMeta();
            if (meta == null) {
                return false;
            }
            try {
                Object key = namespacedKeyConstructor.newInstance(plugin, "kit-editor-cursor");
                Object pdc = getPdc.invoke(meta);
                return Boolean.TRUE.equals(hasPdc.invoke(pdc, key, byteType));
            } catch (ReflectiveOperationException exception) {
                return null;
            }
        }
    }
}
