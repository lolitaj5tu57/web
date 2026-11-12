package com.quitters.profile.dto;

import jakarta.validation.constraints.Size;

/** Optional profile text, with limits matching the profile form. */
public record ProfileUpdateRequest(
        @Size(max = 500) String aboutMe,
        @Size(max = 200) String myGoal) {

    public ProfileUpdateRequest {
        aboutMe = normalize(aboutMe);
        myGoal = normalize(myGoal);
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
