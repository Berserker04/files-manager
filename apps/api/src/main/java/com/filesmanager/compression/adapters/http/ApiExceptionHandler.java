package com.filesmanager.compression.adapters.http;

import com.filesmanager.compression.domain.CompressionRejectedException;
import com.filesmanager.compression.domain.JobNotFoundException;
import com.filesmanager.compression.domain.JobNotReadyException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(JobNotFoundException.class)
    ProblemDetail notFound(JobNotFoundException error) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
        problem.setTitle("Trabajo no encontrado");
        problem.setType(URI.create("urn:files-manager:job-not-found"));
        return problem;
    }

    @ExceptionHandler(JobNotReadyException.class)
    ProblemDetail notReady(JobNotReadyException error) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, error.getMessage());
        problem.setTitle("Trabajo no listo");
        problem.setType(URI.create("urn:files-manager:job-not-ready"));
        return problem;
    }

    @ExceptionHandler(CompressionRejectedException.class)
    ProblemDetail rejected(CompressionRejectedException error) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(error.statusCode()), error.getMessage());
        problem.setTitle("Compresion rechazada");
        problem.setType(URI.create("urn:files-manager:compression-rejected"));
        return problem;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception error) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, error.getMessage());
        problem.setTitle("Error interno");
        problem.setType(URI.create("urn:files-manager:internal-error"));
        return problem;
    }
}
