package com.filesmanager.compression.application.port;

import com.filesmanager.compression.domain.StoredVideo;
import java.util.UUID;
import org.springframework.http.codec.multipart.FilePart;
import reactor.core.publisher.Mono;

public interface FileStoragePort {

    Mono<StoredVideo> store(FilePart file, UUID jobId, String originalFilename);
}
