package com.filesmanager.compression.domain;

import java.nio.file.Path;

public record StoredVideo(Path inputPath, Path outputPath, long sizeBytes) {
}
