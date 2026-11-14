package com.quitters.user.dto;

/** Private owner-only account data. */
public record AccountResponse(Long id, String email, boolean profileComplete) {
}
