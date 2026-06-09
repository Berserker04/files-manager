package com.filesmanager.compression.adapters.http;

import com.filesmanager.compression.domain.CompressionJob;
import java.time.Instant;
import java.util.UUID;

public record JobResponse(
        UUID id,
        String originalFilename,
        String profile,
        String profileLabel,
        String status,
        long originalBytes,
        Long compressedBytes,
        double progress,
        String message,
        Instant createdAt,
        Instant updatedAt,
        Instant finishedAt,
        boolean outputLargerOrEqual,
        Double savingsPercent,
        String downloadUrl) {

    public static JobResponse from(CompressionJob job) {
        Double savings = job.compressedBytes() == null || job.originalBytes() <= 0
                ? null
                : Math.max(0, (1 - ((double) job.compressedBytes() / job.originalBytes())) * 100);
        String downloadUrl = job.compressedBytes() == null
                ? null
                : "/api/videos/compressions/" + job.id() + "/download";
        return new JobResponse(
                job.id(),
                job.originalFilename(),
                job.profile().id(),
                job.profile().label(),
                job.status().name().toLowerCase(),
                job.originalBytes(),
                job.compressedBytes(),
                job.progress(),
                job.message(),
                job.createdAt(),
                job.updatedAt(),
                job.finishedAt(),
                job.outputLargerOrEqual(),
                savings,
                downloadUrl);
    }
}
