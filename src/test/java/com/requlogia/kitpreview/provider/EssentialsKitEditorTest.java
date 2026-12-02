package com.requlogia.kitpreview.provider;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EssentialsKitEditorTest {
    @Test
    void onlyEnablesNativeSlotEditingForEssentialsVersionsThatCanClaimSavedSlots() {
        assertFalse(EssentialsKitProvider.supportsSlotEditing("2.21.2"));
        assertFalse(EssentialsKitProvider.supportsSlotEditing("unknown"));
        assertTrue(EssentialsKitProvider.supportsSlotEditing("2.22.0"));
        assertTrue(EssentialsKitProvider.supportsSlotEditing("2.22.1-dev+24"));
    }

    @Test
    void movingAndSwappingItemsTracksSlotChangesAndPreservesCommands() {
        EssentialsKitEditor editor = new EssentialsKitEditor("$", Arrays.asList(
                "/say hello",
                "diamond_sword 1",
                "slot:10 apple 5",
                "$100"
        ));

        editor.position(1, 0);
        assertTrue(editor.slotsChanged());
        assertTrue(editor.changed());

        EssentialsKitEditor.EditableItem target = new EssentialsKitEditor.EditableItem(2, 10, null);
        editor.move(1, 0, 10, target);
        assertEquals(Arrays.asList(
                "/say hello",
                "slot:10 diamond_sword 1",
                "slot:0 apple 5",
                "$100"
        ), editor.draftLines());
    }

    @Test
    void keepingSameSlotOrRemovingAnItemDoesNotMarkSlotsChanged() {
        EssentialsKitEditor editor = new EssentialsKitEditor("$", Arrays.asList(
                "slot:0 diamond_sword 1",
                "slot:10 apple 5"
        ));

        editor.position(0, 0);
        assertFalse(editor.slotsChanged());
        assertFalse(editor.changed());

        editor.remove(1);
        assertTrue(editor.changed());
        assertFalse(editor.slotsChanged());
    }

    @Test
    void undoingAMoveDoesNotSwitchLayoutWhenAnotherItemIsRemoved() {
        EssentialsKitEditor editor = new EssentialsKitEditor("$", Arrays.asList(
                "slot:0 diamond_sword 1",
                "/say hello",
                "slot:10 apple 5"
        ));

        editor.position(2, 12);
        editor.remove(0);
        assertTrue(editor.slotsChanged());
        editor.position(1, 10);

        assertFalse(editor.slotsChanged());
        assertTrue(editor.changed());
    }

    @Test
    void extraSlotsSaveOnlyPreviewPositionsAndIgnoreStaleMetadata() {
        EssentialsKitEditor editor = new EssentialsKitEditor("$", Arrays.asList("/say hello", "diamond_sword 1"));

        editor.position(1, 41);
        assertTrue(editor.changed());
        assertTrue(editor.slotsChanged());
        assertEquals(Arrays.asList("/say hello", "diamond_sword 1"), editor.draftLines());
        assertEquals(Collections.singletonMap(1, 41),
                EssentialsPreviewSlots.decode(editor.extraSlots(), editor.draftLines()));

        editor.remove(0);
        assertEquals(Collections.singletonMap(0, 41),
                EssentialsPreviewSlots.decode(editor.extraSlots(), editor.draftLines()));
        assertTrue(EssentialsPreviewSlots.decode(editor.extraSlots(), Collections.singletonList("apple 1")).isEmpty());
    }
}
