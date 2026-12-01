package com.requlogia.kitpreview.provider;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EssentialsKitLineTest {
    @Test
    void movingAnItemKeepsItsNativeDefinitionAndCanRemoveTheSlotPrefix() {
        EssentialsKitLine line = EssentialsKitLine.parse("slot:39 iron_helmet 1 name:&aGuard", "$");
        assertEquals("slot:40 iron_helmet 1 name:&aGuard", line.atSlot(40));
        assertEquals("iron_helmet 1 name:&aGuard", line.atSlot(-1));
    }

    @Test
    void parsesExplicitEquipmentSlotsAndSerializedItems() {
        EssentialsKitLine line = EssentialsKitLine.parse("slot:39 @encoded", "€");
        assertEquals(39, line.slot());
        assertEquals("@encoded", line.item());
        assertEquals("slot:39 @replacement", line.replaceItem("@replacement"));
    }

    @Test
    void leavesCommandsAndBothMoneyPrefixesOutOfTheItemList() {
        assertFalse(EssentialsKitLine.parse("/say welcome", "€").isItem());
        assertFalse(EssentialsKitLine.parse("$100", "€").isItem());
        assertFalse(EssentialsKitLine.parse("€100", "€").isItem());
        assertTrue(EssentialsKitLine.parse("stone 1", "").isItem());
    }

    @Test
    void treatsUnknownSlotsAsUnpositionedAndKeepsTheOriginalPrefix() {
        EssentialsKitLine line = EssentialsKitLine.parse("slot:99 stone 1", "$");
        assertEquals(-1, line.slot());
        assertEquals("slot:99 dirt 1", line.replaceItem("dirt 1"));
    }
}
