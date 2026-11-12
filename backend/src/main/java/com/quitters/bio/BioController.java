package com.quitters.bio;

import com.quitters.bio.dto.BioResponse;
import com.quitters.bio.dto.BioUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for the authenticated user's bio. */
@RestController
public class BioController {

    private final BioService bioService;

    public BioController(BioService bioService) {
        this.bioService = bioService;
    }

    @GetMapping("/me/bio")
    public BioResponse getBio(@AuthenticationPrincipal Long userId) {
        return bioService.getBio(userId);
    }

    @GetMapping("/users/{userId}/bio")
    public BioResponse getUserBio(@AuthenticationPrincipal Long viewerId,
            @PathVariable Long userId) {
        return bioService.getUserBio(viewerId, userId);
    }

    @PutMapping("/me/bio")
    public BioResponse updateBio(@AuthenticationPrincipal Long userId,
            @Valid @RequestBody BioUpdateRequest request) {
        return bioService.updateBio(userId, request);
    }
}
