package com.quitters.realtime;

/**
 * Online status of one user: {"id": 7, "online": true}.
 * Returned by GET /users/{id}/presence and pushed to /user/queue/presence.
 */
public record Presence(long id, boolean online) {
}
