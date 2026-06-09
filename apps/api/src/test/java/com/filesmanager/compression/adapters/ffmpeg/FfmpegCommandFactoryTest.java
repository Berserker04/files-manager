package com.filesmanager.compression.adapters.ffmpeg;

import static org.assertj.core.api.Assertions.assertThat;

import com.filesmanager.compression.domain.CompressionProfile;
import com.filesmanager.compression.domain.TranscodeRequest;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FfmpegCommandFactoryTest {

    private final FfmpegCommandFactory factory = new FfmpegCommandFactory();

    @Test
    void buildsSafeArgumentListForHighProfile() {
        TranscodeRequest request = new TranscodeRequest(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                Path.of("/tmp/input clip.mov"),
                Path.of("/tmp/output.mp4"),
                CompressionProfile.HIGH,
                Duration.ofSeconds(10));

        List<String> command = factory.transcodeCommand("ffmpeg", request);

        assertThat(command).containsSequence("-c:v", "libx264");
        assertThat(command).containsSequence("-preset", "slow");
        assertThat(command).containsSequence("-crf", "18");
        assertThat(command).containsSequence("-c:a", "aac");
        assertThat(command).containsSequence("-b:a", "192k");
        assertThat(command).contains(request.inputPath().toString(), request.outputPath().toString());
    }

    @Test
    void probeReadsDurationFromFirstVideoStream() {
        assertThat(factory.probeCommand("ffprobe", Path.of("/tmp/video.mp4")))
                .contains("-select_streams", "v:0", "-show_entries", "format=duration");
    }
}
