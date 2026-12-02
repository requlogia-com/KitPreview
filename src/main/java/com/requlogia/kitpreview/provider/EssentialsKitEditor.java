package com.requlogia.kitpreview.provider;

import com.earth2me.essentials.Kit;
import com.earth2me.essentials.Kits;
import com.earth2me.essentials.config.EssentialsConfiguration;
import com.earth2me.essentials.libs.configurate.CommentedConfigurationNode;
import com.earth2me.essentials.libs.configurate.yaml.YamlConfigurationLoader;
import com.requlogia.kitpreview.menu.Materials;
import net.ess3.api.IEssentials;
import org.bukkit.inventory.ItemStack;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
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
    private final List<Integer> originalSlots = new ArrayList<>();

    EssentialsKitEditor(IEssentials essentials, EssentialsKitProvider provider, String name) throws Exception {
        this.essentials = essentials;
        this.provider = provider;
        this.name = name;
        this.currency = essentials.getSettings().getCurrencySymbol();
        root = essentials.getKits().getFile().toPath();
        original = activeItems();
        EssentialsKitFile file = EssentialsKitFile.open(root, name);
        if (!file.items().equals(original)) {
            throw new IOException("The kit file differs from the active kit. Reload EssentialsX before editing.");
        }
        source = file.path();
        draft = new ArrayList<>(original);
        rememberSlots();
    }

    EssentialsKitEditor(String currency, List<String> items) {
        this.essentials = null;
        this.provider = null;
        this.name = "";
        this.currency = currency;
        this.root = null;
        this.source = null;
        this.original = Collections.unmodifiableList(new ArrayList<>(items));
        this.draft = new ArrayList<>(items);
        rememberSlots();
    }

    private void rememberSlots() {
        for (String line : original) {
            originalSlots.add(EssentialsKitLine.parse(line, currency).slot());
        }
    }
    public List<EditableItem> items() {
        List<EditableItem> result = new ArrayList<>();
        for (int index = 0; index < draft.size(); index++) {
            EssentialsKitLine line = EssentialsKitLine.parse(draft.get(index), currency);
            if (line.isItem()) {
                ItemStack item = null;
                try {
                    ItemStack decoded = provider.decode(line.item());
                    if (!Materials.isAir(decoded)) {
                        item = decoded;
                    }
                } catch (Exception | LinkageError ignored) {
                    // Leave malformed definitions in the draft as explicit editable entries.
                }
                result.add(new EditableItem(index, line.slot(), item));
            }
        }
        return result;
    }

    public void replace(int row, ItemStack item) throws Exception {
        EssentialsKitLine line = EssentialsKitLine.parse(draft.get(row), currency);
        draft.set(row, line.replaceItem(provider.encode(item)));
    }

    public void remove(int row) {
        draft.remove(row);
        originalSlots.remove(row);
    }

    public void move(int row, int sourceSlot, int targetSlot, EditableItem target) {
        if (target != null && target.row() != row) {
            position(target.row(), sourceSlot);
        }
        position(row, targetSlot);
    }

    public void copyTo(ItemStack item, int slot, EditableItem target) throws Exception {
        String line = "slot:" + slot + " " + provider.encode(item);
        if (target == null) {
            draft.add(line);
            originalSlots.add(-1);
        } else {
            draft.set(target.row(), line);
        }
    }

    public void position(int row, int slot) {
        EssentialsKitLine current = EssentialsKitLine.parse(draft.get(row), currency);
        draft.set(row, current.atSlot(slot));
    }

    public boolean changed() {
        return !draft.equals(original);
    }

    public boolean slotsChanged() {
        for (int row = 0; row < draft.size(); row++) {
            if (EssentialsKitLine.parse(draft.get(row), currency).slot() != originalSlots.get(row)) {
                return true;
            }
        }
        return false;
    }

    List<String> draftLines() {
        return Collections.unmodifiableList(new ArrayList<>(draft));
    }

    @FunctionalInterface
    public interface SavePreviewLayout {
        void save() throws Exception;
    }

    public void save(SavePreviewLayout preview) throws Exception {
        if (!changed()) {
            return;
        }
        Kits kits = essentials.getKits();
        synchronized (kits) {
            if (!activeItems().equals(original)) {
                throw new IOException("The active kit changed. Open the editor again.");
            }
            EssentialsKitFile file = EssentialsKitFile.open(root, name);
            if (!file.path().equals(source)) {
                throw new IOException("The kit has moved to a different file. Open the editor again.");
            }
            if (Files.exists(root) && Files.isSameFile(root, file.path())) {
                saveRoot(kits, file, preview);
            } else {
                saveSplitFile(file, preview);
            }
        }
    }

    private void saveRoot(Kits kits, EssentialsKitFile file, SavePreviewLayout preview) throws Exception {
        EssentialsConfiguration config = kits.getRootConfig();
        // Use EssentialsX's write queue for kits.yml so an in-flight /createkit save cannot race a file replacement.
        synchronized (config) {
            YamlConfigurationLoader loader = YamlConfigurationLoader.builder().path(file.path()).build();
            CommentedConfigurationNode activeRoot = config.getRootNode();
            CommentedConfigurationNode diskRoot = loader.load();
            if (config.isTransaction() || !EssentialsKitFile.sameData(activeRoot.raw(), diskRoot.raw())) {
                throw new IOException("EssentialsX kit data is out of sync with kits.yml. Reload EssentialsX if the difference persists.");
            }
            String key = file.section().getName();
            CommentedConfigurationNode itemNode = activeRoot.node("kits", key, "items");
            if (!Objects.equals(itemNode.raw(), original)) {
                throw new IOException("The kit file has changed. Reload EssentialsX and open the editor again.");
            }
            itemNode.set(Collections.unmodifiableList(new ArrayList<>(draft)));
            byte[] written = null;
            try {
                config.blockingSave();
                byte[] current = Files.readAllBytes(file.path());
                String text = new String(current, StandardCharsets.UTF_8);
                CommentedConfigurationNode savedRoot = YamlConfigurationLoader.builder()
                        .source(() -> new BufferedReader(new StringReader(text))).build().load();
                if (!EssentialsKitFile.sameData(activeRoot.raw(), savedRoot.raw())) {
                    throw new IOException("EssentialsX could not verify the saved kits.yml contents.");
                }
                written = current;
                reloadAndVerify(draft);
                preview.save();
            } catch (Exception | LinkageError exception) {
                try {
                    itemNode.set(original);
                    if (written != null) {
                        file.restore(written);
                    }
                    reloadAndVerify(original);
                } catch (Exception | LinkageError rollback) {
                    exception.addSuppressed(rollback);
                }
                throw exception;
            }
        }
    }

    private void saveSplitFile(EssentialsKitFile file, SavePreviewLayout preview) throws Exception {
        byte[] replacement = file.replaceItems(original, draft);
        try {
            reloadAndVerify(draft);
            preview.save();
        } catch (Exception | LinkageError exception) {
            try {
                file.restore(replacement);
                reloadAndVerify(original);
            } catch (Exception | LinkageError rollback) {
                exception.addSuppressed(rollback);
            }
            throw exception;
        }
    }

    private void reloadAndVerify(List<String> expected) throws Exception {
        essentials.getKits().reloadConfig();
        if (!activeItems().equals(expected)) {
            throw new IOException("EssentialsX did not load the edited kit. Open the editor again.");
        }
    }

    private List<String> activeItems() throws Exception {
        if (!essentials.isEnabled()) {
            throw new IOException("EssentialsX is no longer enabled.");
        }
        return Collections.unmodifiableList(new ArrayList<>(new Kit(name, essentials).getItems()));
    }

    public static final class EditableItem {
        private final int row;
        private final int inventorySlot;
        private final ItemStack icon;

        public EditableItem(int row, int inventorySlot, ItemStack icon) {
            this.row = row;
            this.inventorySlot = inventorySlot;
            this.icon = icon;
        }

        public int row() {
            return row;
        }

        public int inventorySlot() {
            return inventorySlot;
        }

        public ItemStack icon() {
            return icon;
        }
    }
}
