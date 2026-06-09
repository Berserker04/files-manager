package com.filesmanager.compression.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record CompressionSettings(
        CompressionMode mode,
        CompressionProfile profile,
        Long targetBytes) {

    private static final BigDecimal BYTES_PER_MEBIBYTE = BigDecimal.valueOf(1024L * 1024L);
    private static final BigDecimal MIN_TARGET_MEBIBYTES = BigDecimal.ONE;
    private static final BigDecimal MAX_TARGET_MEBIBYTES = BigDecimal.valueOf(2048);

    public CompressionSettings {
        if (mode == null) {
            mode = CompressionMode.PROFILE;
        }
        if (profile == null) {
            profile = CompressionProfile.HIGH;
        }
        if (mode == CompressionMode.TARGET_SIZE && targetBytes == null) {
            throw new CompressionRejectedException("Indica el tamano maximo en MB", 400);
        }
        if (mode == CompressionMode.PROFILE) {
            targetBytes = null;
        }
    }

    public static CompressionSettings profile(String profileId) {
        return new CompressionSettings(CompressionMode.PROFILE, CompressionProfile.fromId(profileId), null);
    }

    public static CompressionSettings from(String modeId, String profileId, String targetSizeMb) {
        CompressionMode mode = CompressionMode.fromId(modeId);
        if (mode == CompressionMode.PROFILE) {
            return profile(profileId);
        }
        return targetSize(targetSizeMb);
    }

    public static CompressionSettings targetSize(String targetSizeMb) {
        BigDecimal mebibytes = parseTargetSize(targetSizeMb);
        long targetBytes = mebibytes.multiply(BYTES_PER_MEBIBYTE)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
        return new CompressionSettings(CompressionMode.TARGET_SIZE, CompressionProfile.SMALLER, targetBytes);
    }

    public boolean targetSizeMode() {
        return mode == CompressionMode.TARGET_SIZE;
    }

    private static BigDecimal parseTargetSize(String targetSizeMb) {
        if (targetSizeMb == null || targetSizeMb.isBlank()) {
            throw new CompressionRejectedException("Indica el tamano maximo en MB", 400);
        }
        try {
            BigDecimal value = new BigDecimal(targetSizeMb.trim());
            if (value.compareTo(MIN_TARGET_MEBIBYTES) < 0 || value.compareTo(MAX_TARGET_MEBIBYTES) > 0) {
                throw new CompressionRejectedException("El tamano maximo debe estar entre 1 MB y 2048 MB", 400);
            }
            return value;
        } catch (NumberFormatException error) {
            throw new CompressionRejectedException("El tamano maximo debe ser un numero valido", 400);
        }
    }
}
