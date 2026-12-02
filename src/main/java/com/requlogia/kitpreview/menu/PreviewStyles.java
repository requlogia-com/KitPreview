package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.config.AtomicFiles;
import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.function.Consumer;

public final class PreviewStyles {
    private static final Method DESERIALIZE_BYTES = findDeserializeBytes();
    private final Path file;
    private volatile YamlConfiguration config = emptyConfig();

    public PreviewStyles(Path file) {
        this.file = file;
    }

    public synchronized void reload() throws IOException, InvalidConfigurationException {
        config = load(Files.exists(file) ? Files.readAllBytes(file) : null);
    }

    Style get(KitSummary kit) {
        ConfigurationSection section = find(config, kit);
        if (section == null) {
            return new Style(false, null, null, null, null, null, null, CatalogCard.overrides(null), null);
        }
        return new Style(section.getBoolean("hidden"), PreviewLayout.parse(section.getString("layout"), null),
                section.getString("title"), section.getString("name"), section.getString("icon-material"),
                section.getItemStack("icon-item"), section.getString("icon-data"), CatalogCard.overrides(section),
                section.getString("back-command"));
    }

    synchronized void update(KitSummary kit, Consumer<ConfigurationSection> edit)
            throws IOException, InvalidConfigurationException {
        byte[] previous = Files.exists(file) ? Files.readAllBytes(file) : null;
        YamlConfiguration next = load(previous);
        ConfigurationSection section = find(next, kit);
        if (section == null) {
            ConfigurationSection provider = next.getConfigurationSection(kit.provider());
            if (provider == null) {
                provider = next.createSection(kit.provider());
            }
            section = provider.createSection(kit.name());
        }
        edit.accept(section);
        ConfigurationSection provider = section.getParent();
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
        ConfigurationSection provider = source.getConfigurationSection(kit.provider());
        return provider == null ? null : provider.getConfigurationSection(kit.name());
    }

    private static YamlConfiguration load(byte[] contents) throws InvalidConfigurationException {
        YamlConfiguration yaml = emptyConfig();
        if (contents != null) {
            yaml.loadFromString(new String(contents, StandardCharsets.UTF_8));
        }
        return yaml;
    }

    private static YamlConfiguration emptyConfig() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().pathSeparator('\0');
        return yaml;
    }

    private static Method findDeserializeBytes() {
        try {
            return ItemStack.class.getMethod("deserializeBytes", byte[].class);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    static final class Style {
        private final boolean hidden;
        private final PreviewLayout layout;
        private final String title;
        private final String name;
        private final String iconMaterial;
        private final ItemStack iconItem;
        private final String iconData;
        private final CatalogCard card;
        private final String backCommand;

        Style(boolean hidden, PreviewLayout layout, String title, String name, String iconMaterial,
              ItemStack iconItem, String iconData, CatalogCard card, String backCommand) {
            this.hidden = hidden;
            this.layout = layout;
            this.title = title;
            this.name = name;
            this.iconMaterial = iconMaterial;
            this.iconItem = iconItem;
            this.iconData = iconData;
            this.card = card;
            this.backCommand = backCommand;
        }

        boolean hidden() {
            return hidden;
        }

        PreviewLayout layout() {
            return layout;
        }

        CatalogCard card() {
            return card;
        }

        String backCommand(String defaultCommand) {
            String command = backCommand == null ? defaultCommand : backCommand;
            if (command == null) {
                return "";
            }
            command = command.trim();
            return command.startsWith("/") ? command.substring(1).trim() : command;
        }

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
            if (!Materials.isAir(iconItem)) {
                return MenuView.single(iconItem);
            }
            if (iconData != null && DESERIALIZE_BYTES != null) {
                try {
                    ItemStack item = (ItemStack) DESERIALIZE_BYTES.invoke(null, Base64.getDecoder().decode(iconData));
                    if (!Materials.isAir(item)) {
                        return MenuView.single(item);
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // A stale or malformed item override falls back to the configured material.
                }
            }
            return MenuSettings.item(iconMaterial, settings.catalogIcon(), false);
        }
    }
}
