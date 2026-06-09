package com.filesmanager.compression.adapters.jobstore;

import static org.assertj.core.api.Assertions.assertThat;

import com.filesmanager.compression.domain.CompressionJob;
import com.filesmanager.compression.domain.CompressionProfile;
import com.filesmanager.compression.domain.JobStatus;
import com.filesmanager.compression.domain.StoredVideo;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class InMemoryJobStoreAdapterTest {

    private final InMemoryJobStoreAdapter store = new InMemoryJobStoreAdapter();

    @Test
    void storesUpdatesAndCountsActiveJobs() {
        CompressionJob job = CompressionJob.queued(
                UUID.randomUUID(),
                "clip.mp4",
                CompressionProfile.HIGH,
                new StoredVideo(Path.of("in.mp4"), Path.of("out.mp4"), 100),
                Instant.parse("2026-06-06T00:00:00Z"));

        StepVerifier.create(store.save(job)
                        .then(store.update(job.id(), current -> current.probing(Instant.parse("2026-06-06T00:00:01Z"))))
                        .then(store.countByStatuses(List.of(JobStatus.QUEUED, JobStatus.PROBING))))
                .expectNext(1L)
                .verifyComplete();
    }

    @Test
    void watchEmitsCurrentAndTerminalUpdate() {
        CompressionJob job = CompressionJob.queued(
                UUID.randomUUID(),
                "clip.mp4",
                CompressionProfile.BALANCED,
                new StoredVideo(Path.of("in.mp4"), Path.of("out.mp4"), 100),
                Instant.parse("2026-06-06T00:00:00Z"));

        store.save(job).block();

        StepVerifier.create(store.watch(job.id()))
                .assertNext(current -> assertThat(current.status()).isEqualTo(JobStatus.QUEUED))
                .then(() -> store.update(job.id(), next -> next.failed("boom", Instant.parse("2026-06-06T00:00:02Z"))).block())
                .assertNext(current -> assertThat(current.status()).isEqualTo(JobStatus.FAILED))
                .verifyComplete();
    }
}
