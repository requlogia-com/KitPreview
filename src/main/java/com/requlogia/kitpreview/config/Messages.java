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
        var selected = new YamlConfiguration();
        selected.load(plugin.getDataFolder().toPath().resolve("lang/" + locale + ".yml").toFile());
        var fallback = new YamlConfiguration();
        try (var reader = new InputStreamReader(Objects.requireNonNull(plugin.getResource("lang/en.yml")),
                StandardCharsets.UTF_8)) {
            fallback.load(reader);
        }
        return new Messages(selected, fallback);
    }

    public String text(String key, Object... values) {
        String message = selected.getString(key, fallback.getString(key, key));
        for (int index = 0; index < values.length; index++) {
            message = message.replace("{" + index + "}", String.valueOf(values[index]));
        }
        return message;
    }
}
