package com.requlogia.kitpreview.provider;

import org.bukkit.entity.Player;

import java.util.List;

public interface KitProvider {
    String id();

    List<KitSummary> kits();

    KitContents contents(KitSummary kit, Player viewer) throws Exception;
}
