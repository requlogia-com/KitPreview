package com.requlogia.kitpreview.provider;

import com.earth2me.essentials.Kit;
import com.earth2me.essentials.MetaItemStack;
import com.earth2me.essentials.textreader.KeywordReplacer;
import com.earth2me.essentials.textreader.SimpleTextInput;
import net.ess3.api.IEssentials;
import net.ess3.provider.SerializationProvider;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class EssentialsKitProvider implements KitProvider {
    private final IEssentials essentials;

    public EssentialsKitProvider(IEssentials essentials) {
        this.essentials = essentials;
    }

    @Override
    public String id() {
        return "essentials";
    }

    @Override
    public List<KitSummary> kits() {
        return essentials.getKits().getKitKeys().stream()
                .map(name -> new KitSummary(id(), name, name, true, List.of("essentials.kits." + name)))
                .toList();
    }

    @Override
    public KitContents contents(KitSummary kit, Player viewer) throws Exception {
        var user = essentials.getUser(viewer);
        var input = new SimpleTextInput(new Kit(kit.name(), essentials).getItems());
        var output = new KeywordReplacer(input, user.getSource(), essentials, true, true);
        List<KitContents.Entry> items = new ArrayList<>();
        int unreadable = 0;
        for (String raw : output.getLines()) {
            var line = EssentialsKitLine.parse(raw, essentials.getSettings().getCurrencySymbol());
            if (!line.isItem()) {
                continue;
            }
            try {
                ItemStack item = decode(line.item());
                if (!item.getType().isAir()) {
                    items.add(new KitContents.Entry(line.slot(), item));
                }
            } catch (Exception exception) {
                unreadable++;
            }
        }
        return new KitContents(items, unreadable);
    }

    public EssentialsKitEditor editor(KitSummary kit) throws Exception {
        return new EssentialsKitEditor(essentials, this, kit.name());
    }

    ItemStack decode(String line) throws Exception {
        if (line.startsWith("@")) {
            SerializationProvider serializer = essentials.provider(SerializationProvider.class);
            if (serializer == null) {
                throw new IllegalStateException("EssentialsX item serialization is unavailable");
            }
            return serializer.deserializeItem(Base64.getMimeDecoder().decode(line.substring(1)));
        }

        String[] parts = line.split(" +");
        int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
        ItemStack item = essentials.getItemDb().get(parts[0], amount);
        if (parts.length <= 2 || item.getType().isAir()) {
            return item;
        }
        var meta = new MetaItemStack(item);
        meta.parseStringMeta(null, essentials.getSettings().allowUnsafeEnchantments(), parts, 2, essentials);
        return meta.getItemStack();
    }
}
