package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewStylesTest {
    @TempDir Path directory;

    @Test
    void backCommandInheritsTheGlobalValueAndCanBeOverriddenOrClearedPerKit() throws Exception {
        KitSummary starter = new KitSummary("essentials", "starter", "Starter", true, Collections.emptyList());
        KitSummary vip = new KitSummary("cmi", "vip", "VIP", true, Collections.emptyList());
        PreviewStyles styles = new PreviewStyles(directory.resolve("previews.yml"));

        assertEquals("", styles.get(starter).backCommand(null));
        styles.update(starter, section -> section.set("back-command", " /startermenu "));
        styles.update(vip, section -> section.set("back-command", ""));
        styles.reload();

        assertEquals("startermenu", styles.get(starter).backCommand("/kitmenu"));
        assertEquals("", styles.get(vip).backCommand("/kitmenu"));

        styles.update(starter, section -> section.set("back-command", null));
        assertEquals("kitmenu", styles.get(starter).backCommand(" /kitmenu "));
    }

    @Test
    void catalogCardCanOverrideOrHideProviderInformationWithoutRenamingTheKit() throws Exception {
        KitSummary kit = new KitSummary("essentials", "starter", "Starter", true, Collections.emptyList());
        PreviewStyles styles = new PreviewStyles(directory.resolve("previews.yml"));
        CatalogCard defaults = new CatalogCard("&f{kit}", Collections.singletonList("&7{provider}: {id}"), "EssentialsX");

        styles.update(kit, section -> {
            section.set("catalog-name", "&6Starter Pack");
            section.set("catalog-lore", Collections.singletonList("&7{provider}"));
            section.set("provider-label", "Adventure kits");
        });
        styles.reload();
        PreviewStyles.Style style = styles.get(kit);
        CatalogCard card = style.card().withDefaults(defaults);
        assertEquals("&6Starter Pack", card.name());
        assertEquals("&7Adventure kits", card.render(card.lore().get(0), kit, style.displayName(kit), ""));
        assertEquals("Starter", style.displayName(kit));

        styles.update(kit, section -> section.set("catalog-lore", Collections.emptyList()));
        styles.reload();
        assertEquals(Collections.emptyList(), styles.get(kit).card().withDefaults(defaults).lore());
        styles.update(kit, section -> section.set("catalog-lore", null));
        assertEquals(defaults.lore(), styles.get(kit).card().withDefaults(defaults).lore());
    }

    @Test
    void keepsDottedKitNamesAndDuplicateNamesFromDifferentProvidersSeparate() throws Exception {
        Path file = directory.resolve("previews.yml");
        PreviewStyles styles = new PreviewStyles(file);
        KitSummary essentials = new KitSummary("essentials", "vip.a", "vip.a", true, Collections.emptyList());
        KitSummary cmi = new KitSummary("cmi", "vip.a", "vip.a", true, Collections.emptyList());
        styles.update(essentials, section -> section.set("hidden", true));
        styles.update(cmi, section -> section.set("layout", "INVENTORY"));
        PreviewStyles reloaded = new PreviewStyles(file);
        reloaded.reload();

        assertTrue(reloaded.get(essentials).hidden());
        assertFalse(reloaded.get(cmi).hidden());
        assertEquals(PreviewLayout.INVENTORY, reloaded.get(cmi).layout());
    }

    @Test
    void retainsLastValidSnapshotWhenReloadOrSavingFindsBrokenYaml() throws Exception {
        Path file = directory.resolve("previews.yml");
        PreviewStyles styles = new PreviewStyles(file);
        KitSummary kit = new KitSummary("cmi", "vip", "VIP", true, Collections.emptyList());
        styles.update(kit, section -> section.set("hidden", true));
        Files.write(file, "cmi: [\n".getBytes(StandardCharsets.UTF_8));

        assertThrows(InvalidConfigurationException.class, styles::reload);
        assertThrows(InvalidConfigurationException.class, () -> styles.update(kit, section -> section.set("hidden", false)));
        assertEquals("cmi: [\n", new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        assertTrue(styles.get(kit).hidden());
    }
}
