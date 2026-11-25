package com.quitters.location;

import com.quitters.location.dto.LocationResponse;
import com.quitters.location.dto.LocationUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Coordinates are available only to their owner. */
@RestController
public class LocationController {

    private final LocationService locations;

    public LocationController(LocationService locations) {
        this.locations = locations;
    }

    @GetMapping("/me/location")
    public LocationResponse getLocation(@AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "false") boolean gpsOnly) {
        return gpsOnly ? locations.getGpsPreferences(userId) : locations.getLocation(userId);
    }

    @PutMapping("/me/location")
    public LocationResponse updateLocation(@AuthenticationPrincipal Long userId,
            @Valid @RequestBody LocationUpdateRequest request) {
        return locations.updateLocation(userId, request);
    }
}
