package com.finverse.exception;

/**
 * Thrown when a resource belonging to a different user is accessed.
 * Maps to 404 to avoid leaking resource existence to unauthorized callers.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
