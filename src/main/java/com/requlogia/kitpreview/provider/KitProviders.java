package com.requlogia.kitpreview.provider;

import com.Zrips.CMI.CMI;
import net.ess3.api.IEssentials;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class KitProviders {
    private final PluginManager plugins;
    private final Logger logger;
    private final Set<String> failed = ConcurrentHashMap.newKeySet();

    public KitProviders(PluginManager plugins, Logger logger) {
        this.plugins = plugins;
        this.logger = logger;
    }

    public Optional<KitProvider> provider(String id) {
        switch (id) {
            case "essentials":
                return enabled("Essentials", plugin -> new EssentialsKitProvider((IEssentials) plugin));
            case "cmi":
                return enabled("CMI", plugin -> new CmiKitProvider((CMI) plugin));
            default:
                return Optional.empty();
        }
    }

    public List<KitSummary> kits() {
        List<KitSummary> kits = new ArrayList<>();
        addKits(kits, "essentials");
        addKits(kits, "cmi");
        kits.sort(Comparator.comparing(KitSummary::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(KitSummary::provider));
        return kits;
    }

    public boolean hasMultipleProviders() {
        return plugins.isPluginEnabled("Essentials") && plugins.isPluginEnabled("CMI");
    }

    private void addKits(List<KitSummary> kits, String id) {
        provider(id).ifPresent(provider -> {
            try {
                kits.addAll(provider.kits());
                failed.remove(id);
            } catch (RuntimeException | LinkageError exception) {
                report(id, exception);
            }
        });
    }

    private Optional<KitProvider> enabled(String name, Function<Plugin, KitProvider> create) {
        Plugin plugin = plugins.getPlugin(name);
        if (plugin == null || !plugin.isEnabled()) {
            return Optional.empty();
        }
        try {
            return Optional.of(create.apply(plugin));
        } catch (RuntimeException | LinkageError exception) {
            report(name, exception);
            return Optional.empty();
        }
    }

    private void report(String id, Throwable exception) {
        if (failed.add(id)) {
            logger.log(Level.WARNING, "Could not load kits from " + id, exception);
        }
    }
}
