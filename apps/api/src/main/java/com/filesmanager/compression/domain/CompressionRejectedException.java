package com.filesmanager.compression.domain;

public class CompressionRejectedException extends RuntimeException {

    private final int statusCode;

    public CompressionRejectedException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
