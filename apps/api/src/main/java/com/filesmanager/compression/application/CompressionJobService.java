package com.filesmanager.compression.application;

import com.filesmanager.compression.application.port.CleanupPort;
import com.filesmanager.compression.application.port.FileStoragePort;
import com.filesmanager.compression.application.port.JobStorePort;
import com.filesmanager.compression.application.port.MediaProbePort;
import com.filesmanager.compression.application.port.TranscodePort;
import com.filesmanager.compression.config.CompressionProperties;
import com.filesmanager.compression.domain.CompressionJob;
import com.filesmanager.compression.domain.CompressionProfile;
import com.filesmanager.compression.domain.CompressionRejectedException;
import com.filesmanager.compression.domain.CompressionResult;
import com.filesmanager.compression.domain.JobNotFoundException;
import com.filesmanager.compression.domain.JobNotReadyException;
import com.filesmanager.compression.domain.JobStatus;
import com.filesmanager.compression.domain.MediaMetadata;
import com.filesmanager.compression.domain.StoredVideo;
import com.filesmanager.compression.domain.TranscodeRequest;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;

@Service
public class CompressionJobService implements CompressionUseCase {

    private static final List<JobStatus> ACTIVE_STATUSES = List.of(JobStatus.QUEUED, JobStatus.PROBING, JobStatus.COMPRESSING);

    private final FileStoragePort fileStorage;
    private final CleanupPort cleanup;
    private final JobStorePort jobStore;
    private final MediaProbePort mediaProbe;
    private final TranscodePort transcode;
    private final CompressionProperties properties;
    private final Clock clock;
    private final Sinks.Many<UUID> queue = Sinks.many().unicast().onBackpressureBuffer();
    private Disposable worker;

    @Autowired
    public CompressionJobService(
            FileStoragePort fileStorage,
            CleanupPort cleanup,
            JobStorePort jobStore,
            MediaProbePort mediaProbe,
            TranscodePort transcode,
            CompressionProperties properties) {
        this(fileStorage, cleanup, jobStore, mediaProbe, transcode, properties, Clock.systemUTC());
    }

    CompressionJobService(
            FileStoragePort fileStorage,
            CleanupPort cleanup,
            JobStorePort jobStore,
            MediaProbePort mediaProbe,
            TranscodePort transcode,
            CompressionProperties properties,
            Clock clock) {
        this.fileStorage = fileStorage;
        this.cleanup = cleanup;
        this.jobStore = jobStore;
        this.mediaProbe = mediaProbe;
        this.transcode = transcode;
        this.properties = properties;
        this.clock = clock;
    }

    @PostConstruct
    void startWorker() {
        worker = queue.asFlux()
                .flatMap(this::processJob, 1)
                .subscribe();
    }

    @PreDestroy
    void stopWorker() {
        if (worker != null) {
            worker.dispose();
        }
    }

    @Override
    public Mono<CompressionJob> create(FilePart file, String profileId) {
        CompressionProfile profile = CompressionProfile.fromId(profileId);
        UUID jobId = UUID.randomUUID();
        String filename = cleanFilename(file.filename());

        return ensureCapacity()
                .then(fileStorage.store(file, jobId, filename))
                .flatMap(stored -> validateSize(stored)
                        .then(Mono.defer(() -> saveQueuedJob(jobId, filename, profile, stored))));
    }

    @Override
    public Mono<CompressionJob> find(UUID id) {
        return jobStore.find(id);
    }

    @Override
    public reactor.core.publisher.Flux<CompressionJob> watch(UUID id) {
        return jobStore.watch(id);
    }

    @Override
    public Mono<ResourceDownload> download(UUID id) {
        return jobStore.find(id)
                .flatMap(job -> {
                    if (job.status() != JobStatus.COMPLETED || job.compressedBytes() == null) {
                        return Mono.error(new JobNotReadyException("El video aun no esta listo para descarga"));
                    }
                    return Mono.just(new ResourceDownload(
                            job.outputPath(),
                            downloadName(job.originalFilename()),
                            job.compressedBytes()));
                });
    }

    @Override
    public Mono<Void> delete(UUID id) {
        return jobStore.find(id)
                .flatMap(job -> transcode.cancel(id)
                        .then(jobStore.update(id, current -> current.canceled(now())).onErrorReturn(job))
                        .flatMap(cleanup::deleteFiles)
                        .then(jobStore.remove(id)))
                .onErrorResume(JobNotFoundException.class, ignored -> Mono.empty());
    }

    private Mono<Void> ensureCapacity() {
        return jobStore.countByStatuses(ACTIVE_STATUSES)
                .flatMap(count -> count >= properties.maxQueuedJobs()
                        ? Mono.error(new CompressionRejectedException("La cola de compresion esta llena", 429))
                        : Mono.empty());
    }

    private Mono<Void> validateSize(StoredVideo stored) {
        if (stored.sizeBytes() <= properties.maxFileSizeBytes()) {
            return Mono.empty();
        }
        CompressionJob transientJob = new CompressionJob(
                UUID.randomUUID(),
                "oversize",
                CompressionProfile.HIGH,
                JobStatus.FAILED,
                stored.sizeBytes(),
                null,
                0,
                "Archivo demasiado grande",
                now(),
                now(),
                now(),
                stored.inputPath(),
                stored.outputPath(),
                null,
                false);
        return cleanup.deleteFiles(transientJob)
                .then(Mono.error(new CompressionRejectedException("El archivo supera el limite de 2 GB", 413)));
    }

    private Mono<CompressionJob> saveQueuedJob(UUID jobId, String filename, CompressionProfile profile, StoredVideo stored) {
        return jobStore.save(CompressionJob.queued(jobId, filename, profile, stored, now()))
                .doOnSuccess(job -> {
                    Sinks.EmitResult result = queue.tryEmitNext(job.id());
                    if (result.isFailure()) {
                        jobStore.update(job.id(), current -> current.failed("No se pudo encolar el trabajo", now())).subscribe();
                    }
                });
    }

    private Mono<Void> processJob(UUID id) {
        return jobStore.find(id)
                .filter(job -> !job.isTerminal())
                .flatMap(job -> jobStore.update(id, current -> current.probing(now())))
                .flatMap(job -> mediaProbe.probe(job.inputPath())
                        .flatMap(metadata -> startTranscode(job, metadata)))
                .onErrorResume(error -> failUnlessCanceled(id, error));
    }

    private Mono<Void> startTranscode(CompressionJob job, MediaMetadata metadata) {
        return jobStore.update(job.id(), current -> current.compressing(metadata.duration(), now()))
                .flatMapMany(current -> transcode.transcode(new TranscodeRequest(
                        current.id(),
                        current.inputPath(),
                        current.outputPath(),
                        current.profile(),
                        metadata.duration())))
                .concatMap(progress -> jobStore.update(job.id(), current -> current.progress(progress.percent(), progress.message(), now())))
                .then(Mono.defer(() -> complete(job.id())));
    }

    private Mono<Void> complete(UUID id) {
        return jobStore.find(id)
                .flatMap(job -> Mono.fromCallable(() -> Files.size(job.outputPath()))
                        .subscribeOn(Schedulers.boundedElastic())
                        .flatMap(compressedBytes -> {
                            CompressionResult result = new CompressionResult(
                                    job.originalBytes(),
                                    compressedBytes,
                                    compressedBytes >= job.originalBytes());
                            return jobStore.update(id, current -> current.completed(result, now())).then();
                        }));
    }

    private Mono<Void> failUnlessCanceled(UUID id, Throwable error) {
        return jobStore.find(id)
                .flatMap(job -> {
                    if (job.status() == JobStatus.CANCELED) {
                        return cleanup.deleteFiles(job).then(jobStore.remove(id));
                    }
                    String message = error.getMessage() == null ? "Error de compresion" : error.getMessage();
                    return jobStore.update(id, current -> current.failed(message, now())).then();
                })
                .onErrorResume(JobNotFoundException.class, ignored -> Mono.empty());
    }

    private String cleanFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "video.mp4";
        }
        return filename.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private String downloadName(String originalFilename) {
        String base = originalFilename == null || originalFilename.isBlank() ? "video" : originalFilename;
        int extensionIndex = base.lastIndexOf('.');
        if (extensionIndex > 0) {
            base = base.substring(0, extensionIndex);
        }
        return base + "-compressed.mp4";
    }

    private Instant now() {
        return clock.instant();
    }
}
