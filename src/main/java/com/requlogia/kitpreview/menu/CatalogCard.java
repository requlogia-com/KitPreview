package com.requlogia.kitpreview.menu;

import com.requlogia.kitpreview.provider.KitSummary;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CatalogCard {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(kit|id|provider|provider_id|preview_hint)}");
    private final String name;
    private final List<String> lore;
    private final String providerLabel;

    CatalogCard(String name, List<String> lore, String providerLabel) {
        this.name = name;
        this.lore = lore;
        this.providerLabel = providerLabel;
    }

    String name() {
        return name;
    }

    List<String> lore() {
        return lore;
    }

    String providerLabel() {
        return providerLabel;
    }

    static CatalogCard overrides(ConfigurationSection section) {
        if (section == null) {
            return new CatalogCard(null, null, null);
        }
        return new CatalogCard(section.getString("catalog-name"), lore(section, "catalog-lore"),
                section.getString("provider-label"));
    }

    static CatalogCard defaults(ConfigurationSection config, KitSummary kit) {
        String defaultProvider;
        switch (kit.provider()) {
            case "essentials":
                defaultProvider = "EssentialsX";
                break;
            case "cmi":
                defaultProvider = "CMI";
                break;
            default:
                defaultProvider = kit.provider();
                break;
        }
        List<String> lore = lore(config, "menu.catalog-item-lore");
        return new CatalogCard(config.getString("menu.catalog-item-name", "&f{kit}"),
                lore == null ? Arrays.asList("&7{provider} &8· &7{id}", "{preview_hint}") : lore,
                config.getString("menu.provider-labels." + kit.provider(), defaultProvider));
    }

    private static List<String> lore(ConfigurationSection section, String key) {
        return section.isList(key) ? Collections.unmodifiableList(new ArrayList<>(section.getStringList(key))) : null;
    }

    CatalogCard withDefaults(CatalogCard defaults) {
        return new CatalogCard(name == null ? defaults.name : name, lore == null ? defaults.lore : lore,
                providerLabel == null ? defaults.providerLabel : providerLabel);
    }

    String render(String template, KitSummary kit, String displayName, String hint) {
        Map<String, String> values = new HashMap<>();
        values.put("kit", displayName);
        values.put("id", kit.id());
        values.put("provider", providerLabel);
        values.put("provider_id", kit.provider());
        values.put("preview_hint", hint);
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(values.get(matcher.group(1))));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }
}
