package com.quitters.location.dto;

/** Private owner-only effective coordinates and radius. */
public record LocationResponse(Double latitude, Double longitude, int maxRadiusKm) {
}
