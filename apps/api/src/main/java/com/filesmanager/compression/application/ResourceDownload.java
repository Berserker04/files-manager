package com.filesmanager.compression.application;

import java.nio.file.Path;

public record ResourceDownload(Path path, String filename, long sizeBytes) {
}
