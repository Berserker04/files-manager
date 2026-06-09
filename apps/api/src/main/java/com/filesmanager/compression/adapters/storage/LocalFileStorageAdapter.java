package com.filesmanager.compression.adapters.storage;

import com.filesmanager.compression.application.port.CleanupPort;
import com.filesmanager.compression.application.port.FileStoragePort;
import com.filesmanager.compression.config.CompressionProperties;
import com.filesmanager.compression.domain.CompressionJob;
import com.filesmanager.compression.domain.StoredVideo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class LocalFileStorageAdapter implements FileStoragePort, CleanupPort {

    private final Path storageRoot;

    public LocalFileStorageAdapter(CompressionProperties properties) {
        this.storageRoot = properties.storageRoot();
    }

    @Override
    public Mono<StoredVideo> store(FilePart file, UUID jobId, String originalFilename) {
        return Mono.fromCallable(() -> preparePaths(jobId, originalFilename))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(paths -> file.transferTo(paths.inputPath())
                        .then(Mono.fromCallable(() -> new StoredVideo(
                                        paths.inputPath(),
                                        paths.outputPath(),
                                        Files.size(paths.inputPath())))
                                .subscribeOn(Schedulers.boundedElastic())));
    }

    @Override
    public Mono<Void> deleteFiles(CompressionJob job) {
        return Mono.fromCallable(() -> {
                    deleteIfPresent(job.inputPath());
                    deleteIfPresent(job.outputPath());
                    return true;
                })
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    private StoredPaths preparePaths(UUID jobId, String originalFilename) throws Exception {
        Path inputDir = storageRoot.resolve("input");
        Path outputDir = storageRoot.resolve("output");
        Files.createDirectories(inputDir);
        Files.createDirectories(outputDir);

        String cleanName = originalFilename == null || originalFilename.isBlank()
                ? "video"
                : originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_");
        Path inputPath = inputDir.resolve(jobId + "-" + cleanName);
        Path outputPath = outputDir.resolve(jobId + ".mp4");
        return new StoredPaths(inputPath, outputPath);
    }

    private void deleteIfPresent(Path path) throws IOException {
        if (path != null) {
            Files.deleteIfExists(path);
        }
    }

    private record StoredPaths(Path inputPath, Path outputPath) {
    }
}
