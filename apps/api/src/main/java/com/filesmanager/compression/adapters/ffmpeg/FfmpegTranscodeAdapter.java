package com.filesmanager.compression.adapters.ffmpeg;

import com.filesmanager.compression.application.port.TranscodePort;
import com.filesmanager.compression.config.CompressionProperties;
import com.filesmanager.compression.domain.CompressionProgress;
import com.filesmanager.compression.domain.TranscodeRequest;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

@Component
public class FfmpegTranscodeAdapter implements TranscodePort {

    private final CompressionProperties properties;
    private final FfmpegCommandFactory commandFactory;
    private final ConcurrentMap<UUID, Process> running = new ConcurrentHashMap<>();

    @Autowired
    public FfmpegTranscodeAdapter(CompressionProperties properties) {
        this(properties, new FfmpegCommandFactory());
    }

    FfmpegTranscodeAdapter(CompressionProperties properties, FfmpegCommandFactory commandFactory) {
        this.properties = properties;
        this.commandFactory = commandFactory;
    }

    @Override
    public Flux<CompressionProgress> transcode(TranscodeRequest request) {
        List<String> command = commandFactory.transcodeCommand(properties.ffmpegBinary(), request);
        return Flux.create(sink -> scheduleTranscode(request, command, sink), FluxSink.OverflowStrategy.LATEST);
    }

    @Override
    public Mono<Void> cancel(UUID jobId) {
        return Mono.fromRunnable(() -> {
            Process process = running.remove(jobId);
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        });
    }

    private void scheduleTranscode(TranscodeRequest request, List<String> command, FluxSink<CompressionProgress> sink) {
        Scheduler.Worker worker = Schedulers.boundedElastic().createWorker();
        sink.onDispose(worker::dispose);
        worker.schedule(() -> runTranscode(request, command, sink));
    }

    private void runTranscode(TranscodeRequest request, List<String> command, FluxSink<CompressionProgress> sink) {
        StringBuilder recentOutput = new StringBuilder();
        try {
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();
            running.put(request.jobId(), process);
            sink.onCancel(() -> destroy(request.jobId()));

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null && !sink.isCancelled()) {
                    appendRecent(recentOutput, line);
                    parseProgress(line, request.duration())
                            .ifPresent(sink::next);
                }
            }

            int exitCode = process.waitFor();
            running.remove(request.jobId());
            if (exitCode == 0 && !sink.isCancelled()) {
                sink.complete();
                return;
            }
            if (!sink.isCancelled()) {
                sink.error(new IllegalStateException("FFmpeg fallo con codigo " + exitCode + ": " + recentOutput));
            }
        } catch (Exception error) {
            running.remove(request.jobId());
            if (!sink.isCancelled()) {
                sink.error(error);
            }
        }
    }

    static Optional<CompressionProgress> parseProgress(String line, Duration duration) {
        if (!line.startsWith("out_time_ms=") || duration == null || duration.isZero()) {
            return Optional.empty();
        }

        String rawOutTime = line.substring("out_time_ms=".length()).trim();
        if (rawOutTime.isBlank() || rawOutTime.equalsIgnoreCase("N/A")) {
            return Optional.empty();
        }

        long outTimeMicros;
        try {
            outTimeMicros = Long.parseLong(rawOutTime);
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }

        if (outTimeMicros < 0) {
            return Optional.empty();
        }

        double durationMicros = duration.toNanos() / 1_000.0;
        double percent = Math.min(99, (outTimeMicros / durationMicros) * 100);
        return Optional.of(new CompressionProgress(percent, "Comprimiendo"));
    }

    private void appendRecent(StringBuilder output, String line) {
        output.append(line).append('\n');
        if (output.length() > 2000) {
            output.delete(0, output.length() - 2000);
        }
    }

    private void destroy(UUID jobId) {
        Process process = running.remove(jobId);
        if (process != null && process.isAlive()) {
            process.destroyForcibly();
        }
    }
}
