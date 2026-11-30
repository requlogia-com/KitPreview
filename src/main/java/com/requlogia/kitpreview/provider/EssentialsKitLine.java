package com.requlogia.kitpreview.provider;

record EssentialsKitLine(int slot, String prefix, String item) {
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
            if (specified >= 0 && specified <= 40) {
                slot = specified;
            }
        } catch (NumberFormatException ignored) {
            // Essentials treats a malformed slot as unspecified.
        }
        return new EssentialsKitLine(slot, line.substring(0, separator + 1), line.substring(separator + 1));
    }

    boolean isItem() {
        return item != null;
    }

    String replaceItem(String replacement) {
        return prefix + replacement;
    }

    String atSlot(int newSlot) {
        return newSlot < 0 ? item : "slot:" + newSlot + " " + item;
    }
}
