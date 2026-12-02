package com.requlogia.kitpreview.provider;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class EssentialsPreviewSlots {
    static final String KEY = "kitpreview-extra-slots";
    private static final int LAST_PREVIEW_SLOT = 53;

    private EssentialsPreviewSlots() {
    }

    static boolean isExtra(int slot) {
        return slot > EssentialsKitLine.LAST_NATIVE_SLOT && slot <= LAST_PREVIEW_SLOT;
    }

    static List<String> encode(List<String> items, List<Integer> slots) {
        List<String> data = new ArrayList<>();
        for (int row = 0; row < slots.size(); row++) {
            int slot = slots.get(row);
            if (isExtra(slot)) {
                data.add(row + ":" + slot);
            }
        }
        if (data.isEmpty()) {
            return null;
        }
        data.add(0, fingerprint(items));
        return data;
    }

    static Map<Integer, Integer> decode(Object value, List<String> items) {
        if (!(value instanceof List<?>)) {
            return Collections.emptyMap();
        }
        List<?> data = (List<?>) value;
        if (data.isEmpty() || !fingerprint(items).equals(data.get(0))) {
            return Collections.emptyMap();
        }
        Map<Integer, Integer> slots = new HashMap<>();
        for (Object entry : data.subList(1, data.size())) {
            if (!(entry instanceof String)) {
                continue;
            }
            String[] pair = ((String) entry).split(":", 2);
            if (pair.length != 2) {
                continue;
            }
            try {
                int row = Integer.parseInt(pair[0]);
                int slot = Integer.parseInt(pair[1]);
                if (row >= 0 && row < items.size() && isExtra(slot)) {
                    slots.put(row, slot);
                }
            } catch (NumberFormatException ignored) {
                // Skip malformed placement metadata.
            }
        }
        return slots;
    }

    private static String fingerprint(List<String> items) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String item : items) {
                byte[] bytes = item.getBytes(StandardCharsets.UTF_8);
                digest.update(Integer.toString(bytes.length).getBytes(StandardCharsets.US_ASCII));
                digest.update((byte) ':');
                digest.update(bytes);
            }
            return Base64.getEncoder().encodeToString(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
