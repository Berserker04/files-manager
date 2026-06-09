package com.filesmanager.compression.application.port;

import com.filesmanager.compression.domain.MediaMetadata;
import java.nio.file.Path;
import reactor.core.publisher.Mono;

public interface MediaProbePort {

    Mono<MediaMetadata> probe(Path inputPath);
}
