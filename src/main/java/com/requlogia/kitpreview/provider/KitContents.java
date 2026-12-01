package com.requlogia.kitpreview.provider;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class KitContents {
    private final List<Entry> items;
    private final int unreadable;

    public KitContents(List<Entry> items, int unreadable) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.unreadable = unreadable;
    }

    public List<Entry> items() {
        return items;
    }

    public int unreadable() {
        return unreadable;
    }

    public static final class Entry {
        private final int slot;
        private final ItemStack item;

        public Entry(int slot, ItemStack item) {
            this.slot = slot;
            this.item = item.clone();
        }

        public int slot() {
            return slot;
        }

        public ItemStack item() {
            return item;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Entry)) {
                return false;
            }
            Entry entry = (Entry) other;
            return slot == entry.slot && Objects.equals(item, entry.item);
        }

        @Override
        public int hashCode() {
            return Objects.hash(slot, item);
        }
    }
}
