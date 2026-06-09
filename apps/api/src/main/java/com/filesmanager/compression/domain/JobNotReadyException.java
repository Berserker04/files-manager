package com.filesmanager.compression.domain;

public class JobNotReadyException extends RuntimeException {

    public JobNotReadyException(String message) {
        super(message);
    }
}
