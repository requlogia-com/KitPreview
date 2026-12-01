package com.requlogia.kitpreview.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

public final class AtomicFiles {
    private AtomicFiles() {
    }

    public static void replace(Path file, byte[] expected, String text) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), ".kitpreview-", ".tmp");
        try {
            Files.write(temporary, text.getBytes(StandardCharsets.UTF_8));
            byte[] current = Files.exists(file) ? Files.readAllBytes(file) : null;
            if (!Arrays.equals(expected, current)) {
                throw new IOException(file.getFileName() + " changed during the edit. Open the editor again.");
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
