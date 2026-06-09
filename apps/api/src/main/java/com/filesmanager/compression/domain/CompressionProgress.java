package com.filesmanager.compression.domain;

public record CompressionProgress(double percent, String message) {

    public CompressionProgress {
        percent = Math.max(0, Math.min(100, percent));
        message = message == null || message.isBlank() ? "Procesando" : message;
    }
}
