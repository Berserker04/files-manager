package com.filesmanager.compression.domain;

import java.time.Duration;

public record MediaMetadata(
        Duration duration,
        int width,
        int height,
        boolean hasAudio,
        double frameRate) {

    public MediaMetadata(Duration duration) {
        this(duration, 0, 0, false, 0);
    }
}
