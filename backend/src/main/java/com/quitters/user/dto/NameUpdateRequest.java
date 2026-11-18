package com.quitters.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NameUpdateRequest(@NotBlank @Size(min = 2, max = 30) String name) {

    public NameUpdateRequest {
        name = name == null ? null : name.strip();
    }
}
