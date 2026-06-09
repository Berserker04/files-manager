package com.filesmanager.compression.adapters.ffmpeg;

import static org.assertj.core.api.Assertions.assertThat;

import com.filesmanager.compression.domain.CompressionProgress;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FfmpegTranscodeAdapterTest {

    @Test
    void ignoresUnavailableOutTimeProgress() {
        assertThat(FfmpegTranscodeAdapter.parseProgress("out_time_ms=N/A", Duration.ofSeconds(10)))
                .isEmpty();
    }

    @Test
    void ignoresInvalidOutTimeProgress() {
        assertThat(FfmpegTranscodeAdapter.parseProgress("out_time_ms=", Duration.ofSeconds(10)))
                .isEmpty();
        assertThat(FfmpegTranscodeAdapter.parseProgress("out_time_ms=not-a-number", Duration.ofSeconds(10)))
                .isEmpty();
        assertThat(FfmpegTranscodeAdapter.parseProgress("out_time_ms=-1", Duration.ofSeconds(10)))
                .isEmpty();
    }

    @Test
    void parsesNumericOutTimeProgress() {
        Optional<CompressionProgress> progress =
                FfmpegTranscodeAdapter.parseProgress("out_time_ms=1000000", Duration.ofSeconds(2));

        assertThat(progress).isPresent();
        assertThat(progress.orElseThrow().percent()).isEqualTo(50);
        assertThat(progress.orElseThrow().message()).isEqualTo("Comprimiendo");
    }
}
