package com.quitters.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /auth/register body: {"email": "...", "password": "..."}. */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull @Size(min = 8, max = 72) String password) {

    // trim before validation runs, so " mia@example.com " counts as a valid email
    public RegisterRequest {
        email = email == null ? null : email.trim();
    }
}
