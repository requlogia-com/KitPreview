package com.requlogia.kitpreview.provider;

import org.bukkit.inventory.ItemStack;

import java.util.List;

public record KitContents(List<Entry> items, int unreadable) {
    public KitContents {
        items = List.copyOf(items);
    }

    public record Entry(int slot, ItemStack item) {
        public Entry {
            item = item.clone();
        }
    }
}
