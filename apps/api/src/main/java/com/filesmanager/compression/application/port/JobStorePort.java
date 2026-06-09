package com.filesmanager.compression.application.port;

import com.filesmanager.compression.domain.CompressionJob;
import com.filesmanager.compression.domain.JobStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface JobStorePort {

    Mono<CompressionJob> save(CompressionJob job);

    Mono<CompressionJob> find(UUID id);

    Mono<CompressionJob> update(UUID id, UnaryOperator<CompressionJob> updater);

    Flux<CompressionJob> watch(UUID id);

    Mono<Long> countByStatuses(List<JobStatus> statuses);

    Mono<List<CompressionJob>> findTerminalBefore(Instant threshold);

    Mono<Void> remove(UUID id);
}
