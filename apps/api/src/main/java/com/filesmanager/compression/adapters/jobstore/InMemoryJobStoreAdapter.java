package com.filesmanager.compression.adapters.jobstore;

import com.filesmanager.compression.application.port.JobStorePort;
import com.filesmanager.compression.domain.CompressionJob;
import com.filesmanager.compression.domain.JobNotFoundException;
import com.filesmanager.compression.domain.JobStatus;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

@Component
public class InMemoryJobStoreAdapter implements JobStorePort {

    private final ConcurrentMap<UUID, CompressionJob> jobs = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, Sinks.Many<CompressionJob>> streams = new ConcurrentHashMap<>();

    @Override
    public Mono<CompressionJob> save(CompressionJob job) {
        jobs.put(job.id(), job);
        stream(job.id()).tryEmitNext(job);
        return Mono.just(job);
    }

    @Override
    public Mono<CompressionJob> find(UUID id) {
        CompressionJob job = jobs.get(id);
        return job == null ? Mono.error(new JobNotFoundException(id)) : Mono.just(job);
    }

    @Override
    public Mono<CompressionJob> update(UUID id, UnaryOperator<CompressionJob> updater) {
        return Mono.defer(() -> {
            CompressionJob current = jobs.get(id);
            if (current == null) {
                return Mono.error(new JobNotFoundException(id));
            }
            CompressionJob updated = updater.apply(current);
            jobs.put(id, updated);
            stream(id).tryEmitNext(updated);
            return Mono.just(updated);
        });
    }

    @Override
    public Flux<CompressionJob> watch(UUID id) {
        return find(id)
                .flatMapMany(current -> Flux.concat(
                        Flux.just(current),
                        stream(id).asFlux()))
                .takeUntil(CompressionJob::isTerminal);
    }

    @Override
    public Mono<Long> countByStatuses(List<JobStatus> statuses) {
        return Mono.fromSupplier(() -> jobs.values().stream()
                .filter(job -> statuses.contains(job.status()))
                .count());
    }

    @Override
    public Mono<List<CompressionJob>> findTerminalBefore(Instant threshold) {
        return Mono.fromSupplier(() -> jobs.values().stream()
                .filter(CompressionJob::isTerminal)
                .filter(job -> job.finishedAt() != null && job.finishedAt().isBefore(threshold))
                .sorted(Comparator.comparing(CompressionJob::finishedAt))
                .toList());
    }

    @Override
    public Mono<Void> remove(UUID id) {
        jobs.remove(id);
        Sinks.Many<CompressionJob> stream = streams.remove(id);
        if (stream != null) {
            stream.tryEmitComplete();
        }
        return Mono.empty();
    }

    private Sinks.Many<CompressionJob> stream(UUID id) {
        return streams.computeIfAbsent(id, ignored -> Sinks.many().multicast().directBestEffort());
    }
}
