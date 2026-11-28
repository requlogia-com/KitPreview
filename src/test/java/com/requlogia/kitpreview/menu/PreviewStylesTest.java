package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewStylesTest {
    @TempDir Path directory;

    @Test
    void keepsDottedKitNamesAndDuplicateNamesFromDifferentProvidersSeparate() throws Exception {
        Path file = directory.resolve("previews.yml");
        var styles = new PreviewStyles(file);
        var essentials = new KitSummary("essentials", "vip.a", "vip.a", true, List.of());
        var cmi = new KitSummary("cmi", "vip.a", "vip.a", true, List.of());
        styles.update(essentials, section -> section.set("hidden", true));
        styles.update(cmi, section -> section.set("layout", "INVENTORY"));
        var reloaded = new PreviewStyles(file);
        reloaded.reload();

        assertTrue(reloaded.get(essentials).hidden());
        assertFalse(reloaded.get(cmi).hidden());
        assertEquals(PreviewLayout.INVENTORY, reloaded.get(cmi).layout());
    }

    @Test
    void retainsLastValidSnapshotWhenReloadOrSavingFindsBrokenYaml() throws Exception {
        Path file = directory.resolve("previews.yml");
        var styles = new PreviewStyles(file);
        var kit = new KitSummary("cmi", "vip", "VIP", true, List.of());
        styles.update(kit, section -> section.set("hidden", true));
        Files.writeString(file, "cmi: [\n");

        assertThrows(InvalidConfigurationException.class, styles::reload);
        assertThrows(InvalidConfigurationException.class, () -> styles.update(kit, section -> section.set("hidden", false)));
        assertEquals("cmi: [\n", Files.readString(file));
        assertTrue(styles.get(kit).hidden());
    }
}
