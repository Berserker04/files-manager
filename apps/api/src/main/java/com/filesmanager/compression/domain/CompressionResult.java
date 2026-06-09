package com.filesmanager.compression.domain;

public record CompressionResult(long originalBytes, long compressedBytes, boolean outputLargerOrEqual) {

    public double savingsPercent() {
        if (originalBytes <= 0) {
            return 0;
        }
        return Math.max(0, (1 - ((double) compressedBytes / originalBytes)) * 100);
    }
}
