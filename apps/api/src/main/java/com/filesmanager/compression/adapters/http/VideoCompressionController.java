package com.filesmanager.compression.adapters.http;

import com.filesmanager.compression.application.CompressionUseCase;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.http.codec.multipart.FormFieldPart;
import org.springframework.http.codec.multipart.Part;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/videos/compressions")
public class VideoCompressionController {

    private final CompressionUseCase compressionUseCase;

    public VideoCompressionController(CompressionUseCase compressionUseCase) {
        this.compressionUseCase = compressionUseCase;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<JobResponse>> create(
            @RequestPart("file") FilePart file,
            @RequestPart(value = "profile", required = false) Part profilePart,
            ServerHttpRequest request) {
        String profile = profilePart instanceof FormFieldPart field ? field.value() : "high";
        return compressionUseCase.create(file, profile)
                .map(JobResponse::from)
                .map(response -> ResponseEntity
                        .created(request.getURI().resolve("/api/videos/compressions/" + response.id()))
                        .body(response));
    }

    @GetMapping("/{id}")
    public Mono<JobResponse> find(@PathVariable UUID id) {
        return compressionUseCase.find(id).map(JobResponse::from);
    }

    @GetMapping(value = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<JobResponse>> events(@PathVariable UUID id) {
        return compressionUseCase.watch(id)
                .map(JobResponse::from)
                .map(response -> ServerSentEvent.builder(response)
                        .id(response.updatedAt().toString())
                        .event(response.status())
                        .build());
    }

    @GetMapping("/{id}/download")
    public Mono<ResponseEntity<FileSystemResource>> download(@PathVariable UUID id) {
        return compressionUseCase.download(id)
                .map(download -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType("video/mp4"))
                        .contentLength(download.sizeBytes())
                        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                                .filename(download.filename(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                        .body(new FileSystemResource(download.path())));
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable UUID id) {
        return compressionUseCase.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }
}
