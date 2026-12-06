package com.academicerp.fees.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/** Business error that maps directly to an HTTP status and a user-friendly message. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final List<String> details;

    public ApiException(HttpStatus status, String message) { this(status, message, List.of()); }

    public ApiException(HttpStatus status, String message, List<String> details) {
        super(message);
        this.status = status;
        this.details = details;
    }

    public static ApiException notFound(String what, Object id) {
        return new ApiException(HttpStatus.NOT_FOUND, what + " with id " + id + " was not found");
    }

    public HttpStatus getStatus() { return status; }
    public List<String> getDetails() { return details; }
}
