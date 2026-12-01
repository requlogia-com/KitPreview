package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.Materials;
import com.requlogia.kitpreview.menu.MenuView;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlatformCompatibilityTest {
    @Test
    void colorizesLegacyAndHexCodesWithoutAdventure() {
        assertEquals(ChatColor.GREEN + "Starter", MenuView.colorize("&aStarter"));
        assertEquals("\u00a7x\u00a71\u00a72\u00a7a\u00a7b\u00a7c\u00a7dTitle", MenuView.colorize("&#12abcdTitle"));
    }

    @Test
    void pluginDescriptorDeclaresFoliaWideApiVersionAndNoExternalLibraries() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/plugin.yml")), StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        assertTrue(yaml.getBoolean("folia-supported"));
        assertEquals("1.13", yaml.getString("api-version"));
        assertFalse(yaml.contains("libraries"));
    }

    @Test
    void detectsNonFoliaTestRuntimeCleanly() {
        assertFalse(PlatformScheduler.isFolia());
    }

    @SuppressWarnings("deprecation")
    @Test
    void resolvesLegacyMaterialsAndAirSafelyAcrossVersions() {
        assertTrue(Materials.isAir((ItemStack) null));
        assertTrue(Materials.isAir(Material.AIR));
        assertFalse(Materials.isAir(Material.STONE));

        ItemStack pane = Materials.stack("GRAY_STAINED_GLASS_PANE");
        assertEquals(Material.STAINED_GLASS_PANE, pane.getType());
        assertEquals((short) 7, pane.getDurability());

        ItemStack spyglass = Materials.stack("SPYGLASS", "ENDER_EYE");
        assertEquals(Material.EYE_OF_ENDER, spyglass.getType());

        ItemStack redDye = Materials.stack("RED_DYE", "ROSE_RED");
        assertEquals(Material.INK_SACK, redDye.getType());
        assertEquals((short) 1, redDye.getDurability());
    }
}
