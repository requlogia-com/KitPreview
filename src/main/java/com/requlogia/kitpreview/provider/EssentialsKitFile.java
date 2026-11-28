package com.requlogia.kitpreview.provider;

import com.requlogia.kitpreview.config.AtomicFiles;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

record EssentialsKitFile(Path path, byte[] original, YamlConfiguration yaml, ConfigurationSection section) {
    static EssentialsKitFile open(Path root, String name) throws IOException, InvalidConfigurationException {
        List<Path> files = new ArrayList<>();
        if (Files.isRegularFile(root)) {
            files.add(root);
        }
        Path directory = root.resolveSibling("kits");
        if (Files.isDirectory(directory)) {
            try (var entries = Files.list(directory)) {
                entries.filter(Files::isRegularFile).filter(file -> file.getFileName().toString().endsWith(".yml"))
                        .forEach(files::add);
            }
        }

        EssentialsKitFile found = null;
        for (Path file : files) {
            Path source = file.toRealPath();
            byte[] bytes = Files.readAllBytes(source);
            var yaml = new YamlConfiguration();
            yaml.options().pathSeparator('\0');
            yaml.loadFromString(new String(bytes, StandardCharsets.UTF_8));
            var kits = yaml.getConfigurationSection("kits");
            if (kits == null) {
                continue;
            }
            for (String key : kits.getKeys(false)) {
                var section = kits.getConfigurationSection(key);
                if (key.equalsIgnoreCase(name) && section != null) {
                    if (found != null) {
                        throw new IOException("The kit has multiple EssentialsX definitions. Keep one source file before editing.");
                    }
                    found = new EssentialsKitFile(source, bytes, yaml, section);
                }
            }
        }
        if (found == null) {
            throw new IOException("The kit was not found in the EssentialsX kit files.");
        }
        return found;
    }

    List<String> items() throws IOException {
        var lines = section.getList("items");
        if (lines == null || lines.stream().anyMatch(line -> !(line instanceof String))) {
            throw new IOException("The EssentialsX kit has an invalid item list.");
        }
        return lines.stream().map(String.class::cast).toList();
    }

    static boolean sameData(Object active, Object disk) {
        if (Objects.equals(active, disk)) {
            return true;
        }
        if (active instanceof Map<?, ?> activeMap && disk instanceof Map<?, ?> diskMap) {
            return activeMap.keySet().equals(diskMap.keySet()) && activeMap.entrySet().stream()
                    .allMatch(entry -> sameData(entry.getValue(), diskMap.get(entry.getKey())));
        }
        if (active instanceof List<?> activeList && disk instanceof List<?> diskList) {
            if (activeList.size() != diskList.size()) {
                return false;
            }
            for (int index = 0; index < activeList.size(); index++) {
                if (!sameData(activeList.get(index), diskList.get(index))) {
                    return false;
                }
            }
            return true;
        }
        if (active instanceof Number activeNumber && disk instanceof Number diskNumber) {
            try {
                return new BigDecimal(activeNumber.toString()).compareTo(new BigDecimal(diskNumber.toString())) == 0;
            } catch (NumberFormatException exception) {
                return false;
            }
        }
        return false;
    }

    String replaceItems(List<String> expected, List<String> updated) throws IOException {
        if (!items().equals(expected)) {
            throw new IOException("The kit file has changed. Reload EssentialsX and open the editor again.");
        }
        section.set("items", updated);
        String replacement = yaml.saveToString();
        AtomicFiles.replace(path, original, replacement);
        return replacement;
    }

    void restore(String replacement) throws IOException {
        AtomicFiles.replace(path, replacement.getBytes(StandardCharsets.UTF_8), new String(original, StandardCharsets.UTF_8));
    }
}
