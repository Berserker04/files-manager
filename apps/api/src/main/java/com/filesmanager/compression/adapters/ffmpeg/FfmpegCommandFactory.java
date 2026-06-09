package com.filesmanager.compression.adapters.ffmpeg;

import com.filesmanager.compression.domain.TranscodeRequest;
import java.nio.file.Path;
import java.util.List;

public class FfmpegCommandFactory {

    public List<String> probeCommand(String ffprobeBinary, Path inputPath) {
        return List.of(
                ffprobeBinary,
                "-v", "error",
                "-select_streams", "v:0",
                "-show_entries", "format=duration",
                "-of", "default=noprint_wrappers=1:nokey=1",
                inputPath.toString());
    }

    public List<String> transcodeCommand(String ffmpegBinary, TranscodeRequest request) {
        return List.of(
                ffmpegBinary,
                "-y",
                "-i", request.inputPath().toString(),
                "-map", "0:v:0",
                "-map", "0:a?",
                "-c:v", "libx264",
                "-preset", request.profile().ffmpegPreset(),
                "-crf", String.valueOf(request.profile().crf()),
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                "-c:a", "aac",
                "-b:a", request.profile().audioBitrate(),
                "-progress", "pipe:1",
                "-nostats",
                request.outputPath().toString());
    }
}
