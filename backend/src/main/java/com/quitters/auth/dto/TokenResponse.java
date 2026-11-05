package com.quitters.auth.dto;

/** Response of register and login: {"token": "..."}. */
public record TokenResponse(String token) {
}
