package com.quitters.realtime;

import com.quitters.auth.JwtService;
import java.util.Optional;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Checks every STOMP frame the browser sends.
 *
 * CONNECT:   must carry "Authorization: Bearer <token>"; the user id becomes the connection's user.
 * SUBSCRIBE: only to the user's own queues (/user/queue/...), never to someone else's.
 * SEND:      only to /app/... (our @MessageMapping handlers).
 *
 * Throwing here rejects the frame; the client gets a STOMP ERROR frame and is disconnected.
 */
@Component
public class StompAuthenticationInterceptor implements ChannelInterceptor {

    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;

    public StompAuthenticationInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // heartbeats
        }

        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            long userId = userIdFrom(accessor.getFirstNativeHeader("Authorization"))
                    .orElseThrow(() -> new MessageDeliveryException("Invalid or missing token"));
            accessor.setUser(new StompPrincipal(userId));
            return message;
        }

        if (command == StompCommand.SUBSCRIBE || command == StompCommand.SEND) {
            if (!(accessor.getUser() instanceof StompPrincipal)) {
                throw new MessageDeliveryException("Not connected");
            }
            String destination = accessor.getDestination();
            String allowedPrefix = command == StompCommand.SUBSCRIBE ? "/user/queue/" : "/app/";
            if (destination == null || !destination.startsWith(allowedPrefix)) {
                throw new MessageDeliveryException("Destination not allowed");
            }
        }
        return message;
    }

    private Optional<Long> userIdFrom(String header) {
        if (header == null || !header.startsWith(BEARER)) {
            return Optional.empty();
        }
        return jwtService.parseUserId(header.substring(BEARER.length()));
    }
}
