package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.KitPreviewPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class MenuSettings {
    static final List<Integer> CONTENT_SLOTS = Collections.unmodifiableList(
            IntStream.range(0, MenuView.FULL_SIZE).boxed().collect(Collectors.toList()));
    private static final List<Integer> CATALOG_SLOTS = CONTENT_SLOTS.subList(0, 45);

    private final String catalogTitle;
    private final String previewTitle;
    private final ItemStack catalogIcon;
    private final ItemStack footer;
    private final List<Integer> catalogSlots;
    private final List<Integer> gridSlots;
    private final PreviewLayout layout;

    private MenuSettings(String catalogTitle, String previewTitle, ItemStack catalogIcon, ItemStack footer,
                         List<Integer> catalogSlots, List<Integer> gridSlots, PreviewLayout layout) {
        this.catalogTitle = catalogTitle;
        this.previewTitle = previewTitle;
        this.catalogIcon = catalogIcon;
        this.footer = footer;
        this.catalogSlots = catalogSlots;
        this.gridSlots = gridSlots;
        this.layout = layout;
    }

    String catalogTitle() {
        return catalogTitle;
    }

    String previewTitle() {
        return previewTitle;
    }

    ItemStack catalogIcon() {
        return catalogIcon.clone();
    }

    ItemStack footer() {
        return footer.clone();
    }

    List<Integer> catalogSlots() {
        return catalogSlots;
    }

    List<Integer> gridSlots() {
        return gridSlots;
    }

    PreviewLayout layout() {
        return layout;
    }

    static MenuSettings read(KitPreviewPlugin plugin) {
        FileConfiguration config = plugin.getConfig();
        return new MenuSettings(
                title(config, "menu.catalog-title", "&8Kits", plugin.messages().text("preview.catalog-title")),
                title(config, "menu.preview-title", "&8Kit &7| &f{kit}", plugin.messages().text("preview.title")),
                item(config.getString("menu.catalog-icon"), new ItemStack(Material.CHEST), false),
                item(config.getString("menu.footer"), Materials.stack("GRAY_STAINED_GLASS_PANE"), true),
                slots(config.getIntegerList("menu.catalog-slots"), CATALOG_SLOTS),
                slots(config.getIntegerList("menu.grid-slots"), CONTENT_SLOTS),
                PreviewLayout.parse(config.getString("menu.layout"), PreviewLayout.GRID));
    }

    private static String title(FileConfiguration config, String path, String legacyDefault, String localized) {
        String value = config.getString(path, "");
        return value.trim().isEmpty() || value.equals(legacyDefault) ? localized : value;
    }

    static ItemStack item(String name, ItemStack fallback, boolean allowAir) {
        return Materials.resolveConfigured(name, fallback, allowAir);
    }

    private static List<Integer> slots(List<Integer> configured, List<Integer> available) {
        List<Integer> valid = configured.stream().filter(available::contains).distinct().collect(Collectors.toList());
        return valid.isEmpty() ? available : valid;
    }
}
