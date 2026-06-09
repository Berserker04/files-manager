package com.filesmanager.compression.adapters.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.filesmanager.compression.application.CompressionUseCase;
import com.filesmanager.compression.application.ResourceDownload;
import com.filesmanager.compression.domain.CompressionJob;
import com.filesmanager.compression.domain.CompressionProfile;
import com.filesmanager.compression.domain.CompressionResult;
import com.filesmanager.compression.domain.StoredVideo;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class VideoCompressionControllerTest {

    private final FakeUseCase useCase = new FakeUseCase();
    private final WebTestClient client = WebTestClient.bindToController(new VideoCompressionController(useCase))
            .controllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void createsCompressionJobFromMultipartUpload() {
        MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("profile", "high");
        body.part("file", new NamedByteArrayResource("video".getBytes(), "clip.mp4"))
                .contentType(MediaType.APPLICATION_OCTET_STREAM);

        client.post()
                .uri("/api/videos/compressions")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(body.build()))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.profile").isEqualTo("high")
                .jsonPath("$.status").isEqualTo("queued");

        assertThat(useCase.lastProfile).isEqualTo("high");
    }

    @Test
    void streamsEventsAsSse() {
        client.get()
                .uri("/api/videos/compressions/{id}/events", useCase.job.id())
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("\"status\":\"queued\""));
    }

    private static class FakeUseCase implements CompressionUseCase {

        private final CompressionJob job = CompressionJob.queued(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "clip.mp4",
                CompressionProfile.HIGH,
                new StoredVideo(Path.of("in.mp4"), Path.of("out.mp4"), 100),
                Instant.parse("2026-06-06T00:00:00Z"));
        private String lastProfile;

        @Override
        public Mono<CompressionJob> create(FilePart file, String profileId) {
            lastProfile = profileId;
            return Mono.just(job);
        }

        @Override
        public Mono<CompressionJob> find(UUID id) {
            return Mono.just(job);
        }

        @Override
        public Flux<CompressionJob> watch(UUID id) {
            return Flux.just(job);
        }

        @Override
        public Mono<ResourceDownload> download(UUID id) {
            CompressionJob completed = job.completed(new CompressionResult(100, 70, false), Instant.parse("2026-06-06T00:00:01Z"));
            return Mono.just(new ResourceDownload(completed.outputPath(), "clip-compressed.mp4", 70));
        }

        @Override
        public Mono<Void> delete(UUID id) {
            return Mono.empty();
        }
    }

    private static class NamedByteArrayResource extends ByteArrayResource {

        private final String filename;

        NamedByteArrayResource(byte[] byteArray, String filename) {
            super(byteArray);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }
}
