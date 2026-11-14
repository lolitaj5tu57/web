package com.quitters.realtime;

import com.quitters.access.AccessService;
import com.quitters.exception.ApiException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /users/{id}/presence: is this user online right now?
 * Same visibility rule as the profile, so a stranger gets the same 404 as a missing user.
 * When app.online-status is false this controller does not exist, so the route is a 404 too.
 */
@RestController
@ConditionalOnBooleanProperty("app.online-status")
public class PresenceController {

    private final PresenceTracker presenceTracker;
    private final AccessService accessService;

    public PresenceController(PresenceTracker presenceTracker, AccessService accessService) {
        this.presenceTracker = presenceTracker;
        this.accessService = accessService;
    }

    // JwtFilter stores the user id (a Long) as the principal
    @GetMapping("/users/{id}/presence")
    Presence presence(@AuthenticationPrincipal Long viewerId, @PathVariable long id) {
        if (!accessService.canView(viewerId, id)) {
            throw ApiException.notFound();
        }
        return new Presence(id, presenceTracker.isOnline(id));
    }
}
