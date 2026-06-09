package com.filesmanager.compression.domain;

import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

public record TranscodeRequest(
        UUID jobId,
        Path inputPath,
        Path outputPath,
        CompressionSettings settings,
        MediaMetadata metadata) {

    public CompressionProfile profile() {
        return settings.profile();
    }

    public Duration duration() {
        return metadata.duration();
    }
}
