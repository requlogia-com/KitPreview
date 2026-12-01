package com.requlogia.kitpreview.provider;

import com.Zrips.CMI.CMI;
import com.Zrips.CMI.Containers.CMIPlayerInventory.CMIInventorySlot;
import com.Zrips.CMI.Modules.Kits.Kit;
import com.requlogia.kitpreview.menu.Materials;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class CmiKitProvider implements KitProvider {
    private final CMI cmi;

    public CmiKitProvider(CMI cmi) {
        this.cmi = cmi;
    }

    @Override
    public String id() {
        return "cmi";
    }

    @Override
    public List<KitSummary> kits() {
        return cmi.getKitsManager().getKitMap().values().stream().map(kit -> {
            String name = kit.getConfigName();
            String displayName = kit.getDisplayName();
            String permission = "cmi.kit." + name.toLowerCase(Locale.ROOT);
            return new KitSummary(id(), name, displayName == null || displayName.trim().isEmpty() ? name : displayName,
                    kit.isEnabled(), Arrays.asList(permission, permission + ".preview"));
        }).collect(Collectors.toList());
    }

    @Override
    public KitContents contents(KitSummary summary, Player viewer) {
        Kit kit = cmi.getKitsManager().getKitMap().values().stream()
                .filter(candidate -> candidate.getConfigName().equals(summary.name()))
                .findFirst().orElseThrow(IllegalStateException::new);
        List<KitContents.Entry> entries = new ArrayList<>();
        List<ItemStack> items = kit.getItems(viewer);
        if (items != null) {
            for (int index = 0; index < items.size(); index++) {
                add(entries, index < 36 ? index : -1, items.get(index));
            }
        }
        add(entries, 36, kit.getExtraItem(viewer, CMIInventorySlot.Boots));
        add(entries, 37, kit.getExtraItem(viewer, CMIInventorySlot.Pants));
        add(entries, 38, kit.getExtraItem(viewer, CMIInventorySlot.ChestPlate));
        add(entries, 39, kit.getExtraItem(viewer, CMIInventorySlot.Helmet));
        add(entries, 40, kit.getExtraItem(viewer, CMIInventorySlot.OffHand));
        return new KitContents(entries, 0);
    }

    private static void add(List<KitContents.Entry> entries, int slot, ItemStack item) {
        if (!Materials.isAir(item)) {
            entries.add(new KitContents.Entry(slot, item));
        }
    }
}
