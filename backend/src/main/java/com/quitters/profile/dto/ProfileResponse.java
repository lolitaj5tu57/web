package com.quitters.profile.dto;

/** Profile text; picture data is served by the picture endpoints. */
public record ProfileResponse(Long id, String aboutMe, String myGoal) {
}
