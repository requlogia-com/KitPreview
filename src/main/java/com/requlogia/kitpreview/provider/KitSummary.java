package com.requlogia.kitpreview.provider;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class KitSummary {
    private final String provider;
    private final String name;
    private final String displayName;
    private final boolean enabled;
    private final List<String> permissions;

    public KitSummary(String provider, String name, String displayName, boolean enabled, List<String> permissions) {
        this.provider = provider;
        this.name = name;
        this.displayName = displayName;
        this.enabled = enabled;
        this.permissions = Collections.unmodifiableList(new ArrayList<>(permissions));
    }

    public String provider() {
        return provider;
    }

    public String name() {
        return name;
    }

    public String displayName() {
        return displayName;
    }

    public boolean enabled() {
        return enabled;
    }

    public List<String> permissions() {
        return permissions;
    }

    public String id() {
        return provider + ":" + name;
    }

    public boolean canView(Player player) {
        return enabled && (player.hasPermission("kitpreview.view.all") || permissions.stream().anyMatch(player::hasPermission));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof KitSummary)) {
            return false;
        }
        KitSummary that = (KitSummary) other;
        return enabled == that.enabled
                && Objects.equals(provider, that.provider)
                && Objects.equals(name, that.name)
                && Objects.equals(displayName, that.displayName)
                && Objects.equals(permissions, that.permissions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(provider, name, displayName, enabled, permissions);
    }
}
