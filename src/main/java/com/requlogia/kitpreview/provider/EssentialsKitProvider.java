package com.requlogia.kitpreview.provider;

import com.earth2me.essentials.Kit;
import com.earth2me.essentials.MetaItemStack;
import com.earth2me.essentials.User;
import com.earth2me.essentials.textreader.KeywordReplacer;
import com.earth2me.essentials.textreader.SimpleTextInput;
import com.requlogia.kitpreview.menu.Materials;
import net.ess3.api.IEssentials;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class EssentialsKitProvider implements KitProvider {
    private static final Pattern VERSION = Pattern.compile("^(\\d+)\\.(\\d+)\\.\\d+(?:[-+].*)?$");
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
                .map(name -> new KitSummary(id(), name, name, true, Collections.singletonList("essentials.kits." + name)))
                .collect(Collectors.toList());
    }

    @Override
    public KitContents contents(KitSummary kit, Player viewer) throws Exception {
        User user = essentials.getUser(viewer);
        List<String> definitions = new Kit(kit.name(), essentials).getItems();
        Map<String, Object> active = essentials.getKits().getKit(kit.name());
        Object data = active == null ? null : active.get(EssentialsPreviewSlots.KEY);
        Map<Integer, Integer> extraSlots = EssentialsPreviewSlots.decode(data, definitions);
        SimpleTextInput input = new SimpleTextInput(definitions);
        KeywordReplacer output = new KeywordReplacer(input, user.getSource(), essentials, true, true);
        List<KitContents.Entry> items = new ArrayList<>();
        int unreadable = 0;
        List<String> lines = output.getLines();
        for (int row = 0; row < lines.size(); row++) {
            EssentialsKitLine line = EssentialsKitLine.parse(lines.get(row), essentials.getSettings().getCurrencySymbol());
            if (!line.isItem()) {
                continue;
            }
            try {
                ItemStack item = decode(line.item());
                if (!Materials.isAir(item)) {
                    items.add(new KitContents.Entry(extraSlots.getOrDefault(row, line.slot()), item));
                }
            } catch (Exception | LinkageError exception) {
                unreadable++;
            }
        }
        return new KitContents(items, unreadable);
    }

    public EssentialsKitEditor editor(KitSummary kit) throws Exception {
        if (!supportsSlotEditing()) {
            throw new IllegalStateException("EssentialsX 2.22.0 or later is required for slot editing");
        }
        return new EssentialsKitEditor(essentials, this, kit.name());
    }

    public boolean supportsSlotEditing() {
        return supportsSlotEditing(essentials.getDescription().getVersion());
    }

    static boolean supportsSlotEditing(String providerVersion) {
        Matcher version = VERSION.matcher(providerVersion);
        if (!version.matches()) {
            return false;
        }
        int major = Integer.parseInt(version.group(1));
        int minor = Integer.parseInt(version.group(2));
        return major > 2 || (major == 2 && minor >= 22);
    }

    ItemStack decode(String line) throws Exception {
        if (line.startsWith("@")) {
            return EssentialsSerialization.deserialize(essentials, line.substring(1));
        }

        String[] parts = line.split(" +");
        int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
        ItemStack item = essentials.getItemDb().get(parts[0], amount);
        if (parts.length <= 2 || Materials.isAir(item)) {
            return item;
        }
        MetaItemStack meta = new MetaItemStack(item);
        meta.parseStringMeta(null, essentials.getSettings().allowUnsafeEnchantments(), parts, 2, essentials);
        return meta.getItemStack();
    }

    String encode(ItemStack item) throws Exception {
        String bytes = EssentialsSerialization.serializeBytes(essentials, item);
        if (bytes != null) {
            return bytes;
        }
        String text = essentials.getItemDb().serialize(item.clone());
        if (text == null || !item.equals(decode(text))) {
            throw new IOException("EssentialsX could not preserve this item using its text kit format.");
        }
        return text;
    }
}
