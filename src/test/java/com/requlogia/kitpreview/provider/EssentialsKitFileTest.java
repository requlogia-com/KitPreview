package com.requlogia.kitpreview.provider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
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
        Map<String, Object> active = kitMap(8L);
        Map<String, Object> disk = kitMap(8);
        Map<String, Object> externallyChanged = kitMap(12);
        assertTrue(EssentialsKitFile.sameData(active, disk));
        assertFalse(EssentialsKitFile.sameData(active, externallyChanged));
    }

    private static Map<String, Object> kitMap(Number delay) {
        Map<String, Object> kit = new HashMap<>();
        kit.put("delay", delay);
        kit.put("items", Collections.singletonList("stone 1"));
        Map<String, Object> kits = new HashMap<>();
        kits.put("native", kit);
        Map<String, Object> root = new HashMap<>();
        root.put("kits", kits);
        return root;
    }

    @Test
    void updatesOnlyTheOriginalKitInASplitFile() throws Exception {
        Path root = directory.resolve("kits.yml");
        Files.write(root, "kits: {other: {delay: 5, items: [stone 1]}}\n".getBytes(StandardCharsets.UTF_8));
        Path extra = Files.createDirectory(directory.resolve("kits")).resolve("vip.yml");
        String content = "kits:\n"
                + "  VIP:\n"
                + "    delay: 12.5\n"
                + "    custom: true\n"
                + "    items:\n"
                + "    - /say welcome\n"
                + "    - slot:39 iron_helmet 1\n"
                + "    - $20\n";
        Files.write(extra, content.getBytes(StandardCharsets.UTF_8));
        List<String> oldItems = Arrays.asList("/say welcome", "slot:39 iron_helmet 1", "$20");
        List<String> newItems = Arrays.asList("/say welcome", "slot:39 diamond_helmet 1", "$20");
        EssentialsKitFile.open(root, "vip").replaceItems(oldItems, newItems, null);

        Path source = extra.toRealPath();
        EssentialsKitFile kit = EssentialsKitFile.open(root, "VIP");
        assertEquals(source, kit.path());
        assertEquals(newItems, kit.items());
        String updated = new String(Files.readAllBytes(extra), StandardCharsets.UTF_8);
        assertTrue(updated.contains("delay: 12.5"));
        assertTrue(updated.contains("custom: true"));
        assertTrue(new String(Files.readAllBytes(root), StandardCharsets.UTF_8).contains("other"));
    }

    @Test
    void rejectsDuplicateDefinitionsAndStaleFiles() throws Exception {
        Path root = directory.resolve("kits.yml");
        String original = "kits: {vip: {items: [stone 1]}}\n";
        Files.write(root, original.getBytes(StandardCharsets.UTF_8));
        Path extra = Files.createDirectory(directory.resolve("kits")).resolve("vip.yml");
        Files.write(extra, original.getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> EssentialsKitFile.open(root, "vip"));
        Files.delete(extra);

        EssentialsKitFile kit = EssentialsKitFile.open(root, "vip");
        assertThrows(IOException.class, () -> kit.replaceItems(Collections.singletonList("wrong"), Collections.emptyList(), null));
        String changed = "kits: {vip: {items: [dirt 1]}}\n";
        Files.write(root, changed.getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> kit.replaceItems(Collections.singletonList("stone 1"), Collections.emptyList(), null));
        assertEquals(changed, new String(Files.readAllBytes(root), StandardCharsets.UTF_8));
    }
}
