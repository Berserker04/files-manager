package com.filesmanager.compression.domain;

public enum JobStatus {
    QUEUED,
    PROBING,
    COMPRESSING,
    COMPLETED,
    FAILED,
    CANCELED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELED;
    }
}
