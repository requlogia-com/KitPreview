package com.requlogia.kitpreview.provider;

import org.bukkit.entity.Player;

import java.util.List;

public record KitSummary(String provider, String name, String displayName, boolean enabled, List<String> permissions) {
    public KitSummary {
        permissions = List.copyOf(permissions);
    }

    public String id() {
        return provider + ":" + name;
    }

    public boolean canView(Player player) {
        return enabled && (player.hasPermission("kitpreview.view.all") || permissions.stream().anyMatch(player::hasPermission));
    }
}
