package com.requlogia.kitpreview.provider;

import com.earth2me.essentials.Kit;
import com.earth2me.essentials.libs.configurate.yaml.YamlConfigurationLoader;
import net.ess3.api.IEssentials;
import net.ess3.provider.SerializationProvider;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

public final class EssentialsKitEditor {
    private final IEssentials essentials;
    private final EssentialsKitProvider provider;
    private final String name;
    private final String currency;
    private final Path root;
    private final Path source;
    private final List<String> original;
    private final List<String> draft;
    private boolean slotsChanged;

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

    EssentialsKitEditor(String currency, List<String> items) {
        this.essentials = null;
        this.provider = null;
        this.name = "";
        this.currency = currency;
        this.root = null;
        this.source = null;
        this.original = List.copyOf(items);
        this.draft = new ArrayList<>(items);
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

    public void replace(int row, ItemStack item) throws Exception {
        var line = EssentialsKitLine.parse(draft.get(row), currency);
        draft.set(row, line.replaceItem(encode(item)));
    }

    public void remove(int row) {
        draft.remove(row);
    }

    public void move(int row, int sourceSlot, int targetSlot, EditableItem target) {
        if (target != null && target.row() != row) {
            position(target.row(), sourceSlot);
        }
        position(row, targetSlot);
    }

    public void copyTo(ItemStack item, int slot, EditableItem target) throws Exception {
        String line = "slot:" + slot + " " + encode(item);
        slotsChanged = true;
        if (target == null) {
            draft.add(line);
        } else {
            draft.set(target.row(), line);
        }
    }

    public void position(int row, int slot) {
        var current = EssentialsKitLine.parse(draft.get(row), currency);
        if (current.slot() != slot) {
            slotsChanged = true;
        }
        draft.set(row, current.atSlot(slot));
    }

    public boolean changed() {
        return !draft.equals(original);
    }

    public boolean slotsChanged() {
        return slotsChanged;
    }

    List<String> draftLines() {
        return List.copyOf(draft);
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
        if (Files.exists(root) && Files.isSameFile(root, file.path())) {
            saveRoot(file);
        } else {
            saveSplitFile(file);
        }
    }

    private void saveRoot(EssentialsKitFile file) throws Exception {
        var kits = essentials.getKits();
        var config = kits.getRootConfig();
        // Use EssentialsX's write queue for kits.yml so an in-flight /createkit save cannot race a file replacement.
        synchronized (config) {
            var loader = YamlConfigurationLoader.builder().path(file.path()).build();
            var activeRoot = config.getRootNode();
            var diskRoot = loader.load();
            if (config.isTransaction() || !EssentialsKitFile.sameData(activeRoot.raw(), diskRoot.raw())) {
                throw new IOException("EssentialsX kit data is out of sync with kits.yml. Reload EssentialsX if the difference persists.");
            }
            String key = file.section().getName();
            var itemNode = activeRoot.node("kits", key, "items");
            if (!Objects.equals(itemNode.raw(), original)) {
                throw new IOException("The kit file has changed. Reload EssentialsX and open the editor again.");
            }
            itemNode.set(List.copyOf(draft));
            config.blockingSave();
            try {
                if (!Objects.equals(loader.load().node("kits", key, "items").raw(), draft)) {
                    throw new IOException("EssentialsX could not save the edited items to kits.yml.");
                }
            } catch (Exception exception) {
                itemNode.set(original);
                throw exception;
            }
            reloadAndVerify();
        }
    }

    private void saveSplitFile(EssentialsKitFile file) throws Exception {
        String replacement = file.replaceItems(original, draft);
        try {
            reloadAndVerify();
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

    private void reloadAndVerify() throws Exception {
        essentials.getKits().reloadConfig();
        if (!activeItems().equals(draft)) {
            throw new IOException("EssentialsX did not load the edited kit. Open the editor again.");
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
