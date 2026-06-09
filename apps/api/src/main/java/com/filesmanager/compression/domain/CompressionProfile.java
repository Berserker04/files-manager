package com.filesmanager.compression.domain;

import java.util.Arrays;

public enum CompressionProfile {
    HIGH("high", "Alta calidad", 18, "slow", "192k"),
    BALANCED("balanced", "Balanceado", 21, "slow", "160k"),
    SMALLER("smaller", "Maxima reduccion", 24, "medium", "128k");

    private final String id;
    private final String label;
    private final int crf;
    private final String ffmpegPreset;
    private final String audioBitrate;

    CompressionProfile(String id, String label, int crf, String ffmpegPreset, String audioBitrate) {
        this.id = id;
        this.label = label;
        this.crf = crf;
        this.ffmpegPreset = ffmpegPreset;
        this.audioBitrate = audioBitrate;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public int crf() {
        return crf;
    }

    public String ffmpegPreset() {
        return ffmpegPreset;
    }

    public String audioBitrate() {
        return audioBitrate;
    }

    public static CompressionProfile fromId(String id) {
        String normalized = id == null || id.isBlank() ? HIGH.id : id.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(profile -> profile.id.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new CompressionRejectedException("Perfil de compresion no soportado: " + id, 400));
    }
}
