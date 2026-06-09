package com.filesmanager.compression.application;

import com.filesmanager.compression.application.port.CleanupPort;
import com.filesmanager.compression.application.port.JobStorePort;
import com.filesmanager.compression.config.CompressionProperties;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class CleanupService {

    private final JobStorePort jobStore;
    private final CleanupPort cleanup;
    private final CompressionProperties properties;
    private final Clock clock;

    @Autowired
    public CleanupService(JobStorePort jobStore, CleanupPort cleanup, CompressionProperties properties) {
        this(jobStore, cleanup, properties, Clock.systemUTC());
    }

    CleanupService(JobStorePort jobStore, CleanupPort cleanup, CompressionProperties properties, Clock clock) {
        this.jobStore = jobStore;
        this.cleanup = cleanup;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT10M")
    public void cleanupExpiredJobs() {
        runOnce().subscribe();
    }

    Mono<Void> runOnce() {
        Instant threshold = clock.instant().minus(properties.retention());
        return jobStore.findTerminalBefore(threshold)
                .flatMapMany(Flux::fromIterable)
                .concatMap(job -> cleanup.deleteFiles(job).then(jobStore.remove(job.id())))
                .then();
    }
}
