package com.filesmanager.compression.domain;

import java.util.UUID;

public class JobNotFoundException extends RuntimeException {

    public JobNotFoundException(UUID id) {
        super("Trabajo no encontrado: " + id);
    }
}
