package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.MenuView;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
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
    void pluginDescriptorDeclaresFoliaAndNoExternalLibraryDownloads() throws Exception {
        var yaml = new YamlConfiguration();
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream("/plugin.yml"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        assertTrue(yaml.getBoolean("folia-supported"));
        assertFalse(yaml.contains("libraries"));
    }

    @Test
    void detectsNonFoliaTestRuntimeCleanly() {
        assertFalse(PlatformScheduler.isFolia());
    }
}
