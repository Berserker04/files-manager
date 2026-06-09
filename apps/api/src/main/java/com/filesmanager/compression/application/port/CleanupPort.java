package com.filesmanager.compression.application.port;

import com.filesmanager.compression.domain.CompressionJob;
import reactor.core.publisher.Mono;

public interface CleanupPort {

    Mono<Void> deleteFiles(CompressionJob job);
}
