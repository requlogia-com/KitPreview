package com.requlogia.kitpreview.provider;

final class EssentialsKitLine {
    static final int LAST_NATIVE_SLOT = 40;
    private final int slot;
    private final String prefix;
    private final String item;

    private EssentialsKitLine(int slot, String prefix, String item) {
        this.slot = slot;
        this.prefix = prefix;
        this.item = item;
    }

    static EssentialsKitLine parse(String line, String currencySymbol) {
        if (line.startsWith("/") || line.startsWith("$") || (!currencySymbol.isEmpty() && line.startsWith(currencySymbol))) {
            return new EssentialsKitLine(-1, "", null);
        }
        int separator = line.indexOf(' ');
        if (!line.startsWith("slot:") || separator < 0) {
            return new EssentialsKitLine(-1, "", line);
        }
        int slot = -1;
        try {
            int specified = Integer.parseInt(line.substring(5, separator));
            if (specified >= 0 && specified <= LAST_NATIVE_SLOT) {
                slot = specified;
            }
        } catch (NumberFormatException ignored) {
            // Essentials treats a malformed slot as unspecified.
        }
        return new EssentialsKitLine(slot, line.substring(0, separator + 1), line.substring(separator + 1));
    }

    int slot() {
        return slot;
    }

    String item() {
        return item;
    }

    boolean isItem() {
        return item != null;
    }

    String replaceItem(String replacement) {
        return prefix + replacement;
    }

    String atSlot(int newSlot) {
        return withSlot(item, newSlot);
    }

    static String withSlot(String item, int slot) {
        return slot < 0 || slot > LAST_NATIVE_SLOT ? item : "slot:" + slot + " " + item;
    }
}
