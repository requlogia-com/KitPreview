package com.requlogia.kitpreview.menu;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

final class InventoryViews {
    private static final Method TOP_INVENTORY = findMethod("getTopInventory");
    private static final Method GET_CURSOR = findMethod("getCursor");
    private static final Method SET_CURSOR = findMethod("setCursor", ItemStack.class);

    private InventoryViews() {
    }

    static Inventory topInventory(InventoryView view) {
        if (view == null || TOP_INVENTORY == null) {
            return null;
        }
        try {
            return (Inventory) TOP_INVENTORY.invoke(view);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not read top inventory from InventoryView", exception);
        }
    }

    static ItemStack cursor(InventoryView view) {
        if (view == null || GET_CURSOR == null) {
            return null;
        }
        try {
            return (ItemStack) GET_CURSOR.invoke(view);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not read cursor from InventoryView", exception);
        }
    }

    static void setCursor(InventoryView view, ItemStack item) {
        if (view == null || SET_CURSOR == null) {
            return;
        }
        try {
            SET_CURSOR.invoke(view, item);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not update cursor on InventoryView", exception);
        }
    }

    private static Method findMethod(String name, Class<?>... parameters) {
        try {
            return InventoryView.class.getMethod(name, parameters);
        } catch (NoSuchMethodException exception) {
            return null;
        }
    }
}
