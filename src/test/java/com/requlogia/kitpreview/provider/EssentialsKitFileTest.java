package com.requlogia.kitpreview.provider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EssentialsKitFileTest {
    @TempDir Path directory;

    @Test
    void comparesNativeLongCooldownsWithTheSameNumbersParsedFromDisk() {
        var active = Map.of("kits", Map.of("native", Map.of("delay", 8L, "items", List.of("stone 1"))));
        var disk = Map.of("kits", Map.of("native", Map.of("delay", 8, "items", List.of("stone 1"))));
        var externallyChanged = Map.of("kits", Map.of("native", Map.of("delay", 12, "items", List.of("stone 1"))));
        assertTrue(EssentialsKitFile.sameData(active, disk));
        assertFalse(EssentialsKitFile.sameData(active, externallyChanged));
    }

    @Test
    void updatesOnlyTheOriginalKitInASplitFile() throws Exception {
        Path root = directory.resolve("kits.yml");
        Files.writeString(root, "kits: {other: {delay: 5, items: [stone 1]}}\n");
        Path extra = Files.createDirectory(directory.resolve("kits")).resolve("vip.yml");
        Files.writeString(extra, """
                kits:
                  VIP:
                    delay: 12.5
                    custom: true
                    items:
                    - /say welcome
                    - slot:39 iron_helmet 1
                    - $20
                """);
        var oldItems = List.of("/say welcome", "slot:39 iron_helmet 1", "$20");
        var newItems = List.of("/say welcome", "slot:39 diamond_helmet 1", "$20");
        EssentialsKitFile.open(root, "vip").replaceItems(oldItems, newItems);

        Path source = extra.toRealPath();
        var kit = EssentialsKitFile.open(root, "VIP");
        assertEquals(source, kit.path());
        assertEquals(newItems, kit.items());
        assertTrue(Files.readString(extra).contains("delay: 12.5"));
        assertTrue(Files.readString(extra).contains("custom: true"));
        assertTrue(Files.readString(root).contains("other"));
    }

    @Test
    void rejectsDuplicateDefinitionsAndStaleFiles() throws Exception {
        Path root = directory.resolve("kits.yml");
        String original = "kits: {vip: {items: [stone 1]}}\n";
        Files.writeString(root, original);
        Path extra = Files.createDirectory(directory.resolve("kits")).resolve("vip.yml");
        Files.writeString(extra, original);
        assertThrows(IOException.class, () -> EssentialsKitFile.open(root, "vip"));
        Files.delete(extra);

        var kit = EssentialsKitFile.open(root, "vip");
        assertThrows(IOException.class, () -> kit.replaceItems(List.of("wrong"), List.of()));
        var changed = "kits: {vip: {items: [dirt 1]}}\n";
        Files.writeString(root, changed);
        assertThrows(IOException.class, () -> kit.replaceItems(List.of("stone 1"), List.of()));
        assertEquals(changed, Files.readString(root));
    }
}
