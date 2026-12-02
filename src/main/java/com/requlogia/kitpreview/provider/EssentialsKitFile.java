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
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class EssentialsKitFile {
    private final Path path;
    private final byte[] original;
    private final YamlConfiguration yaml;
    private final ConfigurationSection section;

    private EssentialsKitFile(Path path, byte[] original, YamlConfiguration yaml, ConfigurationSection section) {
        this.path = path;
        this.original = original;
        this.yaml = yaml;
        this.section = section;
    }

    Path path() {
        return path;
    }

    ConfigurationSection section() {
        return section;
    }

    static EssentialsKitFile open(Path root, String name) throws IOException, InvalidConfigurationException {
        List<Path> files = new ArrayList<>();
        if (Files.isRegularFile(root)) {
            files.add(root);
        }
        Path directory = root.resolveSibling("kits");
        if (Files.isDirectory(directory)) {
            try (Stream<Path> entries = Files.list(directory)) {
                entries.filter(Files::isRegularFile)
                        .filter(file -> file.getFileName().toString().endsWith(".yml"))
                        .forEach(files::add);
            }
        }

        EssentialsKitFile found = null;
        for (Path file : files) {
            Path source = file.toRealPath();
            byte[] bytes = Files.readAllBytes(source);
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.options().pathSeparator('\0');
            yaml.loadFromString(new String(bytes, StandardCharsets.UTF_8));
            ConfigurationSection kits = yaml.getConfigurationSection("kits");
            if (kits == null) {
                continue;
            }
            for (String key : kits.getKeys(false)) {
                ConfigurationSection section = kits.getConfigurationSection(key);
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
        List<?> lines = section.getList("items");
        if (lines == null || lines.stream().anyMatch(line -> !(line instanceof String))) {
            throw new IOException("The EssentialsX kit has an invalid item list.");
        }
        return lines.stream().map(String.class::cast).collect(Collectors.toList());
    }

    Object extraSlots() {
        return section.get(EssentialsPreviewSlots.KEY);
    }

    static boolean sameData(Object active, Object disk) {
        if (Objects.equals(active, disk)) {
            return true;
        }
        if (active instanceof Map<?, ?> && disk instanceof Map<?, ?>) {
            Map<?, ?> activeMap = (Map<?, ?>) active;
            Map<?, ?> diskMap = (Map<?, ?>) disk;
            return activeMap.keySet().equals(diskMap.keySet()) && activeMap.entrySet().stream()
                    .allMatch(entry -> sameData(entry.getValue(), diskMap.get(entry.getKey())));
        }
        if (active instanceof List<?> && disk instanceof List<?>) {
            List<?> activeList = (List<?>) active;
            List<?> diskList = (List<?>) disk;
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
        if (active instanceof Number && disk instanceof Number) {
            try {
                return new BigDecimal(active.toString()).compareTo(new BigDecimal(disk.toString())) == 0;
            } catch (NumberFormatException exception) {
                return false;
            }
        }
        return false;
    }

    byte[] replaceItems(List<String> expected, List<String> updated, List<String> extraSlots) throws IOException {
        if (!items().equals(expected)) {
            throw new IOException("The kit file has changed. Reload EssentialsX and open the editor again.");
        }
        section.set("items", updated);
        section.set(EssentialsPreviewSlots.KEY, extraSlots);
        String replacement = yaml.saveToString();
        AtomicFiles.replace(path, original, replacement);
        return replacement.getBytes(StandardCharsets.UTF_8);
    }

    void restore(byte[] replacement) throws IOException {
        AtomicFiles.replace(path, replacement, new String(original, StandardCharsets.UTF_8));
    }
}
