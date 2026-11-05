package com.quitters.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Typed view of the {@code app:} section in application.yml.
 * Startup fails if a value is missing or invalid.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Jwt jwt,
        @NotBlank String uploadsDir,
        @NotBlank String corsOrigin
) {

    public record Jwt(
            // HS256 needs a key of at least 256 bits (32 bytes)
            @NotBlank @Size(min = 32) String secret,
            @Min(1) long expirationMinutes
    ) {
    }
}
