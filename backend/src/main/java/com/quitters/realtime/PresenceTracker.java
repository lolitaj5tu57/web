package com.quitters.realtime;

import com.quitters.access.AccessService;
import java.security.Principal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.AbstractSubProtocolEvent;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Knows who is online: a user is online while at least one WebSocket is open.
 *
 * Each browser tab has its own WebSocket session, so we keep the set of open session ids
 * per user. Closing one of two tabs keeps the user online; closing the last one
 * makes them offline. Only those two changes are pushed, to /user/queue/presence of
 * every online user who is allowed to see this user (AccessService).
 *
 * Bonus feature: only active when app.online-status is true.
 */
@Component
@ConditionalOnBooleanProperty("app.online-status")
public class PresenceTracker {

    private final Map<Long, Set<String>> sessionsByUser = new ConcurrentHashMap<>();
    private final SimpMessagingTemplate messagingTemplate;
    private final AccessService accessService;

    public PresenceTracker(SimpMessagingTemplate messagingTemplate,
                           AccessService accessService) {
        this.messagingTemplate = messagingTemplate;
        this.accessService = accessService;
    }

    public boolean isOnline(long userId) {
        return sessionsByUser.containsKey(userId);
    }

    @EventListener
    void onConnected(SessionConnectedEvent event) {
        Long userId = userIdOf(event);
        if (userId == null) {
            return;
        }
        String sessionId = sessionIdOf(event);
        boolean[] cameOnline = {false};
        // compute() runs atomically per user, so two tabs connecting at once are safe
        sessionsByUser.compute(userId, (id, sessions) -> {
            Set<String> open = sessions == null ? new HashSet<>() : sessions;
            cameOnline[0] = open.isEmpty();
            open.add(sessionId);
            return open;
        });
        if (cameOnline[0]) {
            notifyWatchers(new Presence(userId, true));
        }
    }

    @EventListener
    void onDisconnected(SessionDisconnectEvent event) {
        Long userId = userIdOf(event);
        if (userId == null) {
            return;
        }
        String sessionId = event.getSessionId();
        boolean[] wentOffline = {false};
        // Spring may send the disconnect event twice for one session;
        // remove() is false the second time, so we push "offline" only once
        sessionsByUser.computeIfPresent(userId, (id, open) -> {
            if (open.remove(sessionId) && open.isEmpty()) {
                wentOffline[0] = true;
            }
            return open.isEmpty() ? null : open; // null removes the user from the map
        });
        if (wentOffline[0]) {
            notifyWatchers(new Presence(userId, false));
        }
    }

    // Only online users can receive a push, so we check just them.
    // A couple of small queries per online user: fine for one server.
    private void notifyWatchers(Presence change) {
        List<Long> online = List.copyOf(sessionsByUser.keySet());
        for (long watcherId : online) {
            if (watcherId != change.id() && accessService.canView(watcherId, change.id())) {
                messagingTemplate.convertAndSendToUser(
                        Long.toString(watcherId), "/queue/presence", change);
            }
        }
    }

    private static Long userIdOf(AbstractSubProtocolEvent event) {
        Principal user = event.getUser();
        return user instanceof StompPrincipal principal ? principal.userId() : null;
    }

    private static String sessionIdOf(SessionConnectedEvent event) {
        return (String) event.getMessage().getHeaders().get("simpSessionId");
    }
}
