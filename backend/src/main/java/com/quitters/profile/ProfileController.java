package com.quitters.profile;

import com.quitters.profile.dto.ProfileResponse;
import com.quitters.profile.dto.ProfileUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Profile text endpoints, separate from bio matching preferences and pictures. */
@RestController
public class ProfileController {

    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/me/profile")
    public ProfileResponse getProfile(@AuthenticationPrincipal Long userId) {
        return profiles.getProfile(userId);
    }

    @GetMapping("/users/{userId}/profile")
    public ProfileResponse getUserProfile(@AuthenticationPrincipal Long viewerId,
            @PathVariable Long userId) {
        return profiles.getUserProfile(viewerId, userId);
    }

    @PutMapping("/me/profile")
    public ProfileResponse updateProfile(@AuthenticationPrincipal Long userId,
            @Valid @RequestBody ProfileUpdateRequest request) {
        return profiles.updateProfile(userId, request);
    }
}
