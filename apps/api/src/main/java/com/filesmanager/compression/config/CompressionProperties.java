package com.filesmanager.compression.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "compression")
public record CompressionProperties(
        @NotNull Path storageRoot,
        @Min(1) long maxFileSizeBytes,
        @NotNull Duration retention,
        @Min(1) int maxQueuedJobs,
        @NotBlank String allowedOrigins,
        @NotBlank String ffmpegBinary,
        @NotBlank String ffprobeBinary) {
}
