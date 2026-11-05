package com.quitters.realtime;

import java.security.Principal;

/**
 * The logged-in user of one WebSocket connection.
 * getName() is the user id, so the server can push to a user with
 * messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/messages", payload).
 */
public record StompPrincipal(long userId) implements Principal {

    @Override
    public String getName() {
        return Long.toString(userId);
    }
}
