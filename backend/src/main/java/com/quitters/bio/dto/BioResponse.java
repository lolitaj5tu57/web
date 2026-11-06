package com.quitters.bio.dto;

import java.util.List;

/** GET /me/bio and PUT /me/bio response. */
public record BioResponse(
        Long id,
        String city,
        List<String> struggles,
        List<String> beaten,
        List<String> instead,
        String chronotype,
        List<String> checkInStyles,
        String tone) {
}
