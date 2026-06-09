package com.filesmanager.compression.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CompressionProfileTest {

    @Test
    void highProfileKeepsQualityFirstDefaults() {
        CompressionProfile profile = CompressionProfile.fromId("high");

        assertThat(profile.crf()).isEqualTo(18);
        assertThat(profile.ffmpegPreset()).isEqualTo("slow");
        assertThat(profile.audioBitrate()).isEqualTo("192k");
    }

    @Test
    void blankProfileFallsBackToHigh() {
        assertThat(CompressionProfile.fromId(" ").id()).isEqualTo("high");
    }

    @Test
    void rejectsUnknownProfile() {
        assertThatThrownBy(() -> CompressionProfile.fromId("lossless-ish"))
                .isInstanceOf(CompressionRejectedException.class)
                .hasMessageContaining("no soportado");
    }
}
