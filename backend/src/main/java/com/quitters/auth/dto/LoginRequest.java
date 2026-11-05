package com.quitters.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** POST /auth/login body. No format rules here, so wrong input just gives the normal 401. */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {
}
