package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record CatalogCard(String name, List<String> lore, String providerLabel) {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(kit|id|provider|provider_id|preview_hint)}");

    static CatalogCard overrides(ConfigurationSection section) {
        if (section == null) {
            return new CatalogCard(null, null, null);
        }
        return new CatalogCard(section.getString("catalog-name"), lore(section, "catalog-lore"),
                section.getString("provider-label"));
    }

    static CatalogCard defaults(ConfigurationSection config, KitSummary kit) {
        String defaultProvider = switch (kit.provider()) {
            case "essentials" -> "EssentialsX";
            case "cmi" -> "CMI";
            default -> kit.provider();
        };
        var lore = lore(config, "menu.catalog-item-lore");
        return new CatalogCard(config.getString("menu.catalog-item-name", "&f{kit}"),
                lore == null ? List.of("&7{provider} &8· &7{id}", "{preview_hint}") : lore,
                config.getString("menu.provider-labels." + kit.provider(), defaultProvider));
    }

    private static List<String> lore(ConfigurationSection section, String key) {
        return section.isList(key) ? List.copyOf(section.getStringList(key)) : null;
    }

    CatalogCard withDefaults(CatalogCard defaults) {
        return new CatalogCard(name == null ? defaults.name : name, lore == null ? defaults.lore : lore,
                providerLabel == null ? defaults.providerLabel : providerLabel);
    }

    String render(String template, KitSummary kit, String displayName, String hint) {
        var values = Map.of("kit", displayName, "id", kit.id(), "provider", providerLabel,
                "provider_id", kit.provider(), "preview_hint", hint);
        return PLACEHOLDER.matcher(template).replaceAll(match -> Matcher.quoteReplacement(values.get(match.group(1))));
    }
}
