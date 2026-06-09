package com.filesmanager.compression.application.port;

import com.filesmanager.compression.domain.CompressionProgress;
import com.filesmanager.compression.domain.TranscodeRequest;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface TranscodePort {

    Flux<CompressionProgress> transcode(TranscodeRequest request);

    Mono<Void> cancel(UUID jobId);
}
