package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.config.AtomicFiles;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.function.Consumer;

public final class PreviewStyles {
    private final Path file;
    private YamlConfiguration config = emptyConfig();

    public PreviewStyles(Path file) {
        this.file = file;
    }

    public void reload() throws IOException, InvalidConfigurationException {
        config = load(Files.exists(file) ? Files.readAllBytes(file) : null);
    }

    Style get(KitSummary kit) {
        var section = find(config, kit);
        if (section == null) {
            return new Style(false, null, null, null, null, null, CatalogCard.overrides(null));
        }
        return new Style(section.getBoolean("hidden"), PreviewLayout.parse(section.getString("layout"), null),
                section.getString("title"), section.getString("name"), section.getString("icon-material"),
                section.getString("icon-data"), CatalogCard.overrides(section));
    }

    void update(KitSummary kit, Consumer<ConfigurationSection> edit) throws IOException, InvalidConfigurationException {
        byte[] previous = Files.exists(file) ? Files.readAllBytes(file) : null;
        var next = load(previous);
        var section = find(next, kit);
        if (section == null) {
            var provider = next.getConfigurationSection(kit.provider());
            if (provider == null) {
                provider = next.createSection(kit.provider());
            }
            section = provider.createSection(kit.name());
        }
        edit.accept(section);
        var provider = section.getParent();
        if (section.getKeys(false).isEmpty()) {
            provider.set(kit.name(), null);
        }
        if (provider.getKeys(false).isEmpty()) {
            next.set(kit.provider(), null);
        }
        AtomicFiles.replace(file, previous, next.saveToString());
        config = next;
    }

    private static ConfigurationSection find(YamlConfiguration source, KitSummary kit) {
        var provider = source.getConfigurationSection(kit.provider());
        return provider == null ? null : provider.getConfigurationSection(kit.name());
    }

    private static YamlConfiguration load(byte[] contents) throws InvalidConfigurationException {
        var yaml = emptyConfig();
        if (contents != null) {
            yaml.loadFromString(new String(contents, StandardCharsets.UTF_8));
        }
        return yaml;
    }

    private static YamlConfiguration emptyConfig() {
        var yaml = new YamlConfiguration();
        yaml.options().pathSeparator('\0');
        return yaml;
    }

    record Style(boolean hidden, PreviewLayout layout, String title, String name, String iconMaterial, String iconData,
                 CatalogCard card) {
        String displayName(KitSummary kit) {
            return name == null ? kit.displayName() : name;
        }

        String title(KitSummary kit, MenuSettings settings) {
            String template = title == null ? settings.previewTitle() : title;
            return template.replace("{provider}", kit.provider()).replace("{kit}", displayName(kit));
        }

        PreviewLayout layout(MenuSettings settings) {
            return layout == null ? settings.layout() : layout;
        }

        ItemStack icon(MenuSettings settings) {
            if (iconData != null) {
                try {
                    var item = ItemStack.deserializeBytes(Base64.getDecoder().decode(iconData));
                    if (!item.getType().isAir()) {
                        return item.asOne();
                    }
                } catch (RuntimeException ignored) {
                    // A stale or malformed item override falls back to the configured material.
                }
            }
            return new ItemStack(MenuSettings.material(iconMaterial, settings.catalogIcon(), false));
        }
    }
}
