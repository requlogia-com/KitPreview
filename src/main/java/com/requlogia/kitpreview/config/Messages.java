package com.requlogia.kitpreview.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Objects;

public final class Messages {
    private final YamlConfiguration selected;
    private final YamlConfiguration fallback;

    private Messages(YamlConfiguration selected, YamlConfiguration fallback) {
        this.selected = selected;
        this.fallback = fallback;
    }

    public static Messages load(JavaPlugin plugin, String language) throws IOException, InvalidConfigurationException {
        for (String locale : new String[]{"en", "tr"}) {
            String path = "lang/" + locale + ".yml";
            if (Files.notExists(plugin.getDataFolder().toPath().resolve(path))) {
                plugin.saveResource(path, false);
            }
        }
        String locale = "tr".equalsIgnoreCase(language) ? "tr" : "en";
        YamlConfiguration selected = new YamlConfiguration();
        selected.load(plugin.getDataFolder().toPath().resolve("lang/" + locale + ".yml").toFile());
        YamlConfiguration fallback = bundled(plugin, "en");
        if (locale.equals("tr")) {
            YamlConfiguration localized = bundled(plugin, locale);
            localized.setDefaults(fallback);
            fallback = localized;
        }
        return new Messages(selected, fallback);
    }

    private static YamlConfiguration bundled(JavaPlugin plugin, String locale)
            throws IOException, InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(plugin.getResource("lang/" + locale + ".yml")), StandardCharsets.UTF_8)) {
            config.load(reader);
        }
        return config;
    }

    public String text(String key, Object... values) {
        String defaultText = fallback.getString(key);
        String message = selected.getString(key, defaultText != null ? defaultText : key);
        for (int index = 0; index < values.length; index++) {
            message = message.replace("{" + index + "}", String.valueOf(values[index]));
        }
        return message;
    }
}
