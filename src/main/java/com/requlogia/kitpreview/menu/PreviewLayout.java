package com.requlogia.kitpreview.menu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public enum PreviewLayout {
    GRID, INVENTORY;

    public static PreviewLayout parse(String value, PreviewLayout fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    List<List<Placement>> place(List<Integer> itemSlots, List<Integer> gridSlots) {
        return place(itemSlots, gridSlots, Collections.emptyList());
    }

    List<List<Placement>> place(List<Integer> itemSlots, List<Integer> gridSlots, List<Integer> reservedSlots) {
        List<Integer> availableGridSlots = withoutReserved(gridSlots, reservedSlots);
        if (availableGridSlots.isEmpty()) {
            availableGridSlots = withoutReserved(MenuSettings.CONTENT_SLOTS, reservedSlots);
        }
        List<List<Placement>> pages = new ArrayList<>();
        List<Integer> overflow = new ArrayList<>();
        if (this == INVENTORY) {
            pages.add(inventoryPage(itemSlots, overflow, reservedSlots));
        } else {
            IntStream.range(0, itemSlots.size()).forEach(overflow::add);
        }
        for (int start = 0; start < overflow.size(); start += availableGridSlots.size()) {
            List<Placement> page = new ArrayList<>();
            int count = Math.min(availableGridSlots.size(), overflow.size() - start);
            for (int index = 0; index < count; index++) {
                page.add(new Placement(overflow.get(start + index), availableGridSlots.get(index)));
            }
            pages.add(page);
        }
        if (pages.isEmpty()) {
            pages.add(Collections.emptyList());
        }
        return pages;
    }

    private static List<Integer> withoutReserved(List<Integer> slots, List<Integer> reservedSlots) {
        return slots.stream().filter(slot -> !reservedSlots.contains(slot)).collect(Collectors.toList());
    }

    private static List<Placement> inventoryPage(List<Integer> itemSlots, List<Integer> overflow,
                                                 List<Integer> reservedSlots) {
        List<Placement> page = new ArrayList<>();
        boolean[] occupied = new boolean[MenuSettings.CONTENT_SLOTS.size()];
        reservedSlots.forEach(slot -> occupied[slot] = true);
        List<Integer> unplaced = new ArrayList<>();
        for (int index = 0; index < itemSlots.size(); index++) {
            int slot = itemSlots.get(index);
            if (slot < 0 || slot >= occupied.length) {
                unplaced.add(index);
                continue;
            }
            int displaySlot = slot < 9 ? slot + 27 : slot < 36 ? slot - 9 : slot;
            if (occupied[displaySlot]) {
                unplaced.add(index);
                continue;
            }
            page.add(new Placement(index, displaySlot));
            occupied[displaySlot] = true;
        }
        int next = 0;
        for (int slot = 0; slot < 36 && next < unplaced.size(); slot++) {
            if (!occupied[slot]) {
                page.add(new Placement(unplaced.get(next++), slot));
            }
        }
        overflow.addAll(unplaced.subList(next, unplaced.size()));
        return page;
    }

    static int inventorySlot(int menuSlot) {
        if (menuSlot < 27) {
            return menuSlot + 9;
        }
        return menuSlot < 36 ? menuSlot - 27 : menuSlot;
    }

    static final class Placement {
        private final int item;
        private final int menuSlot;

        Placement(int item, int menuSlot) {
            this.item = item;
            this.menuSlot = menuSlot;
        }

        int item() {
            return item;
        }

        int menuSlot() {
            return menuSlot;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Placement)) {
                return false;
            }
            Placement placement = (Placement) other;
            return item == placement.item && menuSlot == placement.menuSlot;
        }

        @Override
        public int hashCode() {
            return Objects.hash(item, menuSlot);
        }
    }
}
