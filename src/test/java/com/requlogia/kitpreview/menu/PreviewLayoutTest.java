package com.requlogia.kitpreview.menu;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PreviewLayoutTest {
    @Test
    void gridFollowsConfiguredOrderAndPaginates() {
        var pages = PreviewLayout.GRID.place(List.of(39, -1, 8), List.of(4, 2));
        assertEquals(List.of(new PreviewLayout.Placement(0, 4), new PreviewLayout.Placement(1, 2)), pages.getFirst());
        assertEquals(List.of(new PreviewLayout.Placement(2, 4)), pages.getLast());
    }

    @Test
    void inventoryKeepsHotbarAndEquipmentAndResolvesCollisions() {
        var pages = PreviewLayout.INVENTORY.place(List.of(-1, 0, 9, 39, 39, 40), List.of(0, 1));
        assertEquals(List.of(new PreviewLayout.Placement(1, 27), new PreviewLayout.Placement(2, 0),
                new PreviewLayout.Placement(3, 39), new PreviewLayout.Placement(5, 40),
                new PreviewLayout.Placement(0, 1), new PreviewLayout.Placement(4, 2)), pages.getFirst());
    }

    @Test
    void emptyKitHasOnePage() {
        assertEquals(List.of(List.of()), PreviewLayout.GRID.place(List.of(), List.of(0)));
    }

    @Test
    void inventoryPlacementRoundTripsEditorSlots() {
        for (int menuSlot = 0; menuSlot <= 40; menuSlot++) {
            int inventorySlot = PreviewLayout.inventorySlot(menuSlot);
            var pages = PreviewLayout.INVENTORY.place(List.of(inventorySlot), MenuSettings.CONTENT_SLOTS);
            assertEquals(List.of(new PreviewLayout.Placement(0, menuSlot)), pages.getFirst());
        }
    }
}
