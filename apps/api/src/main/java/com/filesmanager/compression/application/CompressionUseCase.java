package com.filesmanager.compression.application;

import com.filesmanager.compression.domain.CompressionJob;
import java.util.UUID;
import org.springframework.http.codec.multipart.FilePart;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface CompressionUseCase {

    Mono<CompressionJob> create(FilePart file, String profileId);

    Mono<CompressionJob> find(UUID id);

    Flux<CompressionJob> watch(UUID id);

    Mono<ResourceDownload> download(UUID id);

    Mono<Void> delete(UUID id);
}
