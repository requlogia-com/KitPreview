package com.requlogia.kitpreview.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
        List<List<Placement>> pages = new ArrayList<>();
        List<Integer> overflow = new ArrayList<>();
        if (this == INVENTORY) {
            pages.add(inventoryPage(itemSlots, overflow));
        } else {
            IntStream.range(0, itemSlots.size()).forEach(overflow::add);
        }
        for (int start = 0; start < overflow.size(); start += gridSlots.size()) {
            List<Placement> page = new ArrayList<>();
            int count = Math.min(gridSlots.size(), overflow.size() - start);
            for (int index = 0; index < count; index++) {
                page.add(new Placement(overflow.get(start + index), gridSlots.get(index)));
            }
            pages.add(page);
        }
        if (pages.isEmpty()) {
            pages.add(List.of());
        }
        return pages;
    }

    private static List<Placement> inventoryPage(List<Integer> itemSlots, List<Integer> overflow) {
        List<Placement> page = new ArrayList<>();
        boolean[] occupied = new boolean[41];
        List<Integer> unplaced = new ArrayList<>();
        for (int index = 0; index < itemSlots.size(); index++) {
            int slot = itemSlots.get(index);
            if (slot < 0 || slot > 40) {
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

    record Placement(int item, int menuSlot) {
    }

    static int inventorySlot(int menuSlot) {
        if (menuSlot < 27) {
            return menuSlot + 9;
        }
        return menuSlot < 36 ? menuSlot - 27 : menuSlot;
    }
}
