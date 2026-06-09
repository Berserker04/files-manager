package com.filesmanager.compression.adapters.ffmpeg;

import com.filesmanager.compression.application.port.MediaProbePort;
import com.filesmanager.compression.config.CompressionProperties;
import com.filesmanager.compression.domain.CompressionRejectedException;
import com.filesmanager.compression.domain.MediaMetadata;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class FfmpegMediaProbeAdapter implements MediaProbePort {

    private final CompressionProperties properties;
    private final FfmpegCommandFactory commandFactory;

    @Autowired
    public FfmpegMediaProbeAdapter(CompressionProperties properties) {
        this(properties, new FfmpegCommandFactory());
    }

    FfmpegMediaProbeAdapter(CompressionProperties properties, FfmpegCommandFactory commandFactory) {
        this.properties = properties;
        this.commandFactory = commandFactory;
    }

    @Override
    public Mono<MediaMetadata> probe(Path inputPath) {
        return Mono.fromCallable(() -> runProbe(inputPath))
                .subscribeOn(Schedulers.boundedElastic());
    }

    private MediaMetadata runProbe(Path inputPath) throws Exception {
        List<String> command = commandFactory.probeCommand(properties.ffprobeBinary(), inputPath);
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int exitCode = process.waitFor();
        if (exitCode != 0 || output.isBlank()) {
            throw new CompressionRejectedException("El archivo no parece ser un video valido", 400);
        }

        double seconds = Double.parseDouble(output.lines().findFirst().orElse("0"));
        if (seconds <= 0) {
            throw new CompressionRejectedException("No se pudo leer la duracion del video", 400);
        }
        return new MediaMetadata(Duration.ofMillis((long) (seconds * 1000)));
    }
}
