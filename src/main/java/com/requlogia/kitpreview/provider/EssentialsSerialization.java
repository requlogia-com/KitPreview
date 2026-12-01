package com.requlogia.kitpreview.provider;

import net.ess3.api.IEssentials;
import net.ess3.provider.SerializationProvider;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.Base64;

final class EssentialsSerialization {
    private EssentialsSerialization() {
    }

    static ItemStack deserialize(IEssentials essentials, String encoded) throws Exception {
        SerializationProvider serializer = essentials.provider(SerializationProvider.class);
        if (serializer == null) {
            throw new IllegalStateException("EssentialsX item serialization is unavailable");
        }
        return serializer.deserializeItem(Base64.getMimeDecoder().decode(encoded));
    }

    static String serialize(IEssentials essentials, ItemStack item) throws Exception {
        SerializationProvider serializer = essentials.provider(SerializationProvider.class);
        if (serializer == null) {
            throw new IOException("EssentialsX item serialization is unavailable on this server.");
        }
        return "@" + Base64.getEncoder().encodeToString(serializer.serializeItem(item.clone()));
    }
}
