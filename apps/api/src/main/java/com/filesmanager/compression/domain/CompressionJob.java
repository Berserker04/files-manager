package com.filesmanager.compression.domain;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record CompressionJob(
        UUID id,
        String originalFilename,
        CompressionProfile profile,
        JobStatus status,
        long originalBytes,
        Long compressedBytes,
        double progress,
        String message,
        Instant createdAt,
        Instant updatedAt,
        Instant finishedAt,
        Path inputPath,
        Path outputPath,
        Duration duration,
        boolean outputLargerOrEqual) {

    public static CompressionJob queued(
            UUID id,
            String originalFilename,
            CompressionProfile profile,
            StoredVideo storedVideo,
            Instant now) {
        return new CompressionJob(
                id,
                originalFilename,
                profile,
                JobStatus.QUEUED,
                storedVideo.sizeBytes(),
                null,
                0,
                "En cola",
                now,
                now,
                null,
                storedVideo.inputPath(),
                storedVideo.outputPath(),
                null,
                false);
    }

    public CompressionJob probing(Instant now) {
        return with(JobStatus.PROBING, null, 5, "Validando video", now, null, null, false);
    }

    public CompressionJob compressing(Duration mediaDuration, Instant now) {
        return with(JobStatus.COMPRESSING, null, Math.max(progress, 8), "Comprimiendo", now, mediaDuration, null, false);
    }

    public CompressionJob progress(double percent, String currentMessage, Instant now) {
        return with(status, compressedBytes, percent, currentMessage, now, duration, finishedAt, outputLargerOrEqual);
    }

    public CompressionJob completed(CompressionResult result, Instant now) {
        String completedMessage = result.outputLargerOrEqual()
                ? "Video ya optimizado: el resultado no redujo peso"
                : "Compresion completada";
        return with(JobStatus.COMPLETED, result.compressedBytes(), 100, completedMessage, now, duration, now, result.outputLargerOrEqual());
    }

    public CompressionJob failed(String reason, Instant now) {
        return with(JobStatus.FAILED, compressedBytes, progress, reason, now, duration, now, outputLargerOrEqual);
    }

    public CompressionJob canceled(Instant now) {
        return with(JobStatus.CANCELED, compressedBytes, progress, "Cancelado", now, duration, now, outputLargerOrEqual);
    }

    public boolean isTerminal() {
        return status.isTerminal();
    }

    private CompressionJob with(
            JobStatus nextStatus,
            Long nextCompressedBytes,
            double nextProgress,
            String nextMessage,
            Instant nextUpdatedAt,
            Duration nextDuration,
            Instant nextFinishedAt,
            boolean nextOutputLargerOrEqual) {
        return new CompressionJob(
                id,
                originalFilename,
                profile,
                nextStatus,
                originalBytes,
                nextCompressedBytes,
                nextProgress,
                nextMessage,
                createdAt,
                nextUpdatedAt,
                nextFinishedAt,
                inputPath,
                outputPath,
                nextDuration,
                nextOutputLargerOrEqual);
    }
}
