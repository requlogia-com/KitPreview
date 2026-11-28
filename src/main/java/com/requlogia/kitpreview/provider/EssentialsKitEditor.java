package com.requlogia.kitpreview.provider;

import com.earth2me.essentials.Kit;
import net.ess3.api.IEssentials;
import net.ess3.provider.SerializationProvider;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class EssentialsKitEditor {
    private final IEssentials essentials;
    private final EssentialsKitProvider provider;
    private final String name;
    private final String currency;
    private final Path root;
    private final Path source;
    private final List<String> original;
    private final List<String> draft;

    EssentialsKitEditor(IEssentials essentials, EssentialsKitProvider provider, String name) throws Exception {
        this.essentials = essentials;
        this.provider = provider;
        this.name = name;
        this.currency = essentials.getSettings().getCurrencySymbol();
        root = essentials.getKits().getFile().toPath();
        original = activeItems();
        var file = EssentialsKitFile.open(root, name);
        if (!file.items().equals(original)) {
            throw new IOException("The kit file differs from the active kit. Reload EssentialsX before editing.");
        }
        source = file.path();
        draft = new ArrayList<>(original);
    }

    public List<EditableItem> items() {
        List<EditableItem> result = new ArrayList<>();
        for (int index = 0; index < draft.size(); index++) {
            var line = EssentialsKitLine.parse(draft.get(index), currency);
            if (line.isItem()) {
                ItemStack item = null;
                try {
                    ItemStack decoded = provider.decode(line.item());
                    if (!decoded.getType().isAir()) {
                        item = decoded;
                    }
                } catch (Exception ignored) {
                    // Leave malformed definitions in the draft as explicit editable entries.
                }
                result.add(new EditableItem(index, line.slot(), item));
            }
        }
        return result;
    }

    public void add(ItemStack item) throws Exception {
        draft.add(encode(item));
    }

    public void replace(int row, ItemStack item) throws Exception {
        var line = EssentialsKitLine.parse(draft.get(row), currency);
        draft.set(row, line.replaceItem(encode(item)));
    }

    public void remove(int row) {
        draft.remove(row);
    }

    public boolean changed() {
        return !draft.equals(original);
    }

    public void save() throws Exception {
        if (!changed()) {
            return;
        }
        if (!activeItems().equals(original)) {
            throw new IOException("The active kit changed. Open the editor again.");
        }
        var file = EssentialsKitFile.open(root, name);
        if (!file.path().equals(source)) {
            throw new IOException("The kit has moved to a different file. Open the editor again.");
        }
        String replacement = file.replaceItems(original, draft);
        try {
            essentials.getKits().reloadConfig();
            if (!activeItems().equals(draft)) {
                throw new IOException("EssentialsX did not load the edited kit. Open the editor again.");
            }
        } catch (Exception | LinkageError exception) {
            try {
                file.restore(replacement);
                essentials.getKits().reloadConfig();
            } catch (Exception | LinkageError rollback) {
                exception.addSuppressed(rollback);
            }
            throw exception;
        }
    }

    private List<String> activeItems() throws Exception {
        if (!essentials.isEnabled()) {
            throw new IOException("EssentialsX is no longer enabled.");
        }
        return List.copyOf(new Kit(name, essentials).getItems());
    }

    private String encode(ItemStack item) throws Exception {
        var serializer = essentials.provider(SerializationProvider.class);
        if (serializer == null) {
            throw new IOException("EssentialsX item serialization is unavailable on this server.");
        }
        return "@" + Base64.getEncoder().encodeToString(serializer.serializeItem(item.clone()));
    }

    public record EditableItem(int row, int inventorySlot, ItemStack icon) {
    }
}
