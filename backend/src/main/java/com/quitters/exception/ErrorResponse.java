package com.quitters.exception;

/** Body of every error response: {"error": "NOT_FOUND", "message": "Not found"}. */
public record ErrorResponse(String error, String message) {
}
