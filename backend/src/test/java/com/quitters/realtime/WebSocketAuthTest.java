package com.quitters.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quitters.auth.JwtService;
import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

// starts the real server on a random port and connects like the browser does
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketAuthTest {

    @LocalServerPort
    int port;

    @Autowired
    JwtService jwtService;

    @Autowired
    SimpMessagingTemplate messagingTemplate;

    final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());

    WebSocketAuthTest() {
        client.setMessageConverter(new StringMessageConverter());
    }

    @AfterEach
    void stop() {
        client.stop();
    }

    StompSession connect(String authorization) throws Exception {
        StompHeaders headers = new StompHeaders();
        if (authorization != null) {
            headers.add("Authorization", authorization);
        }
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
    }

    @Test
    void connectWithoutTokenIsRejected() {
        assertThatThrownBy(() -> connect(null)).isNotNull();
    }

    @Test
    void connectWithBadTokenIsRejected() {
        assertThatThrownBy(() -> connect("Bearer not-a-token")).isNotNull();
    }

    @Test
    void userReceivesOwnMessagesOnly() throws Exception {
        StompSession user42 = connect("Bearer " + jwtService.createToken(42));
        StompSession user7 = connect("Bearer " + jwtService.createToken(7));
        BlockingQueue<String> inbox42 = subscribe(user42, "/user/queue/test");
        BlockingQueue<String> inbox7 = subscribe(user7, "/user/queue/test");

        // the subscription is registered asynchronously, so retry until it arrives
        String received = null;
        for (int i = 0; i < 50 && received == null; i++) {
            messagingTemplate.convertAndSendToUser("42", "/queue/test", "hello 42");
            received = inbox42.poll(100, TimeUnit.MILLISECONDS);
        }
        assertThat(received).isEqualTo("hello 42");
        assertThat(inbox7.poll(300, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void subscribingOutsideOwnQueuesDisconnects() throws Exception {
        StompSession session = connect("Bearer " + jwtService.createToken(42));
        session.subscribe("/queue/test-user123", new StringHandler(new LinkedBlockingQueue<>()));
        for (int i = 0; i < 50 && session.isConnected(); i++) {
            Thread.sleep(100);
        }
        assertThat(session.isConnected()).isFalse();
    }

    BlockingQueue<String> subscribe(StompSession session, String destination) {
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StringHandler(inbox));
        return inbox;
    }

    record StringHandler(BlockingQueue<String> inbox) implements StompFrameHandler {
        @Override
        public Type getPayloadType(StompHeaders headers) {
            return String.class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            inbox.add((String) payload);
        }
    }
}
