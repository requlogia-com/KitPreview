package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.stream.IntStream;

record MenuSettings(String catalogTitle, String previewTitle, Material catalogIcon, Material footer,
                    List<Integer> catalogSlots, List<Integer> gridSlots, PreviewLayout layout) {
    static final List<Integer> CONTENT_SLOTS = IntStream.range(0, 45).boxed().toList();

    static MenuSettings read(KitPreviewPlugin plugin) {
        var config = plugin.getConfig();
        return new MenuSettings(title(config, "menu.catalog-title", "&8Kits", plugin.messages().text("preview.catalog-title")),
                title(config, "menu.preview-title", "&8Kit &7| &f{kit}", plugin.messages().text("preview.title")),
                material(config.getString("menu.catalog-icon"), Material.CHEST, false),
                material(config.getString("menu.footer"), Material.GRAY_STAINED_GLASS_PANE, true),
                slots(config.getIntegerList("menu.catalog-slots")), slots(config.getIntegerList("menu.grid-slots")),
                PreviewLayout.parse(config.getString("menu.layout"), PreviewLayout.GRID));
    }

    private static String title(FileConfiguration config, String path, String legacyDefault, String localized) {
        String value = config.getString(path, "");
        return value.isBlank() || value.equals(legacyDefault) ? localized : value;
    }

    static Material material(String name, Material fallback, boolean allowAir) {
        Material material = name == null ? null : Material.matchMaterial(name);
        if (material == null || material.isLegacy() || (!material.isItem() && !(allowAir && material.isAir()))) {
            return fallback;
        }
        return material;
    }

    private static List<Integer> slots(List<Integer> configured) {
        var valid = configured.stream().filter(CONTENT_SLOTS::contains).distinct().toList();
        return valid.isEmpty() ? CONTENT_SLOTS : valid;
    }
}
