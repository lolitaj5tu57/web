package com.quitters.realtime;

import com.quitters.config.AppProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Real-time connection: the browser opens one WebSocket to /ws and talks STOMP over it.
 *
 * Browser -> server: SEND to /app/... (e.g. /app/typing)
 * Server -> browser: pushes to /user/queue/... (e.g. /user/queue/messages),
 * only that user receives it
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final AppProperties props;
    private final StompAuthenticationInterceptor authInterceptor;

    public WebSocketConfig(AppProperties props, StompAuthenticationInterceptor authInterceptor) {
        this.props = props;
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // plain WebSocket, no SockJS fallback (no polling); same origin rule as CORS
        registry.addEndpoint("/ws").setAllowedOrigins(props.corsOrigin());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // in-memory broker, enough for one server
        registry.enableSimpleBroker("/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
