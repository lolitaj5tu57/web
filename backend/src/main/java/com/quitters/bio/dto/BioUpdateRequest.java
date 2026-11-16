package com.quitters.bio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** PUT /me/bio body; the user ID comes from the authenticated request. */
public record BioUpdateRequest(
        @NotBlank String city,
        @NotNull @Size(min = 1, max = 3) List<@NotNull String> struggles,
        @Size(max = 12) List<@NotNull String> beaten,
        @NotNull @Size(min = 1, max = 5) List<@NotNull String> instead,
        @NotBlank String chronotype,
        @NotNull @Size(min = 1, max = 3) List<@NotNull String> checkInStyles,
        @NotBlank String tone) {

    public BioUpdateRequest {
        city = city == null ? null : city.trim();
        beaten = beaten == null ? List.of() : beaten;
    }
}
