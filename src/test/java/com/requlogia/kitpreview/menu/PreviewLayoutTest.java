package com.requlogia.kitpreview.menu;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PreviewLayoutTest {
    @Test
    void playerGridKeepsTheCompassAndPageControlsClearWithoutLosingItems() {
        List<List<PreviewLayout.Placement>> pages = PreviewMenus.playerPages(
                PreviewLayout.GRID, Collections.nCopies(54, -1), MenuSettings.CONTENT_SLOTS);

        assertEquals(2, pages.size());
        assertEquals(50, pages.get(0).size());
        assertEquals(new PreviewLayout.Placement(53, 3), pages.get(1).get(3));
        assertFalse(pages.stream().flatMap(List::stream)
                .anyMatch(placement -> Arrays.asList(45, 47, 49, 53).contains(placement.menuSlot())));
    }

    @Test
    void playerInventoryMovesAnItemThatWouldOccupyTheCompassSlot() {
        List<List<PreviewLayout.Placement>> pages = PreviewMenus.playerPages(
                PreviewLayout.INVENTORY, Arrays.asList(49, 45, 53), MenuSettings.CONTENT_SLOTS);

        assertEquals(Collections.singletonList(Arrays.asList(
                new PreviewLayout.Placement(1, 45),
                new PreviewLayout.Placement(2, 53),
                new PreviewLayout.Placement(0, 0)
        )), pages);
    }

    @Test
    void playerGridUsesAvailableCellsWhenConfiguredSlotsOnlyContainTheCompass() {
        List<List<PreviewLayout.Placement>> pages = PreviewMenus.playerPages(
                PreviewLayout.GRID, Arrays.asList(-1, -1), Collections.singletonList(49));

        assertEquals(Collections.singletonList(Arrays.asList(
                new PreviewLayout.Placement(0, 0), new PreviewLayout.Placement(1, 1))), pages);
    }

    @Test
    void gridUsesAllSixRowsBeforeStartingAnotherPage() {
        List<List<PreviewLayout.Placement>> pages = PreviewLayout.GRID.place(
                Collections.nCopies(55, -1), MenuSettings.CONTENT_SLOTS);

        assertEquals(2, pages.size());
        assertEquals(54, pages.get(0).size());
        assertEquals(new PreviewLayout.Placement(53, 53), pages.get(0).get(53));
        assertEquals(Collections.singletonList(new PreviewLayout.Placement(54, 0)), pages.get(1));
    }

    @Test
    void gridFollowsConfiguredOrderAndPaginates() {
        List<List<PreviewLayout.Placement>> pages = PreviewLayout.GRID.place(Arrays.asList(39, -1, 8), Arrays.asList(4, 2));
        assertEquals(Arrays.asList(new PreviewLayout.Placement(0, 4), new PreviewLayout.Placement(1, 2)), pages.get(0));
        assertEquals(Collections.singletonList(new PreviewLayout.Placement(2, 4)), pages.get(pages.size() - 1));
    }

    @Test
    void inventoryKeepsHotbarAndEquipmentAndResolvesCollisions() {
        List<List<PreviewLayout.Placement>> pages = PreviewLayout.INVENTORY.place(
                Arrays.asList(-1, 0, 9, 39, 39, 40), Arrays.asList(0, 1));
        assertEquals(Arrays.asList(
                new PreviewLayout.Placement(1, 27),
                new PreviewLayout.Placement(2, 0),
                new PreviewLayout.Placement(3, 39),
                new PreviewLayout.Placement(5, 40),
                new PreviewLayout.Placement(0, 1),
                new PreviewLayout.Placement(4, 2)
        ), pages.get(0));
    }

    @Test
    void emptyKitHasOnePage() {
        assertEquals(Collections.singletonList(Collections.emptyList()),
                PreviewLayout.GRID.place(Collections.emptyList(), Collections.singletonList(0)));
    }

    @Test
    void inventoryPlacementRoundTripsEditorSlots() {
        for (int menuSlot = 0; menuSlot < 54; menuSlot++) {
            int inventorySlot = PreviewLayout.inventorySlot(menuSlot);
            List<List<PreviewLayout.Placement>> pages = PreviewLayout.INVENTORY.place(
                    Collections.singletonList(inventorySlot), MenuSettings.CONTENT_SLOTS);
            assertEquals(Collections.singletonList(new PreviewLayout.Placement(0, menuSlot)), pages.get(0));
        }
    }
}
