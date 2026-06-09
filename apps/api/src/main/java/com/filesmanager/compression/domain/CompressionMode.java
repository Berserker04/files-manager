package com.filesmanager.compression.domain;

import java.util.Arrays;

public enum CompressionMode {
    PROFILE("profile"),
    TARGET_SIZE("target_size");

    private final String id;

    CompressionMode(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static CompressionMode fromId(String id) {
        String normalized = id == null || id.isBlank() ? PROFILE.id : id.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(mode -> mode.id.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new CompressionRejectedException("Modo de compresion no soportado: " + id, 400));
    }
}
