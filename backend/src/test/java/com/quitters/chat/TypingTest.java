package com.quitters.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.quitters.auth.JwtService;
import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

// Real server on a random port with the typing bonus switched on. Each user has one socket:
// they send /app/typing on it and listen to /user/queue/typing on it.
// Not @Transactional (the server runs in other threads); test users are deleted afterwards.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.typing-indicator=true")
@AutoConfigureMockMvc
class TypingTest {

    @LocalServerPort
    int port;

    @Autowired
    JwtService jwtService;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());

    long mia;
    long tom;
    long eve;
    long chat;

    TypingTest() {
        // pushes arrive as application/json; read and write them as plain text
        client.setMessageConverter(new StringMessageConverter() {
            @Override
            protected boolean supportsMimeType(MessageHeaders headers) {
                return true;
            }
        });
    }

    @BeforeEach
    void createChat() throws Exception {
        mia = createUser("mia@typing.test");
        tom = createUser("tom@typing.test");
        eve = createUser("eve@typing.test");
        connect(mia, tom);
        connect(mia, eve); // Eve knows Mia, but is not in the Mia-Tom chat
        String body = mockMvc.perform(post("/chats/with/" + tom)
                        .header("Authorization", bearer(mia)))
                .andReturn().getResponse().getContentAsString();
        chat = ((Number) JsonPath.read(body, "$.chatId")).longValue();
    }

    @AfterEach
    void cleanUp() {
        client.stop();
        // connections and chats are removed by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@typing.test'");
    }

    @Test
    void typingReachesTheOtherUserOnly() throws Exception {
        Socket miaSocket = open(mia);
        Socket tomSocket = open(tom);

        miaSocket.send("{\"chatId\":" + chat + "}");

        assertThat(next(tomSocket)).isEqualTo(
                "{\"chatId\":" + chat + ",\"userId\":" + mia + ",\"typing\":true}");
        assertThat(nothing(miaSocket)).isTrue(); // never told about my own typing
    }

    @Test
    void stoppingIsPushedToo() throws Exception {
        Socket miaSocket = open(mia);
        Socket tomSocket = open(tom);

        miaSocket.send("{\"chatId\":" + chat + ",\"typing\":false}");

        assertThat((Boolean) JsonPath.read(next(tomSocket), "$.typing")).isFalse();
    }

    @Test
    void someoneOutsideTheChatPushesNothing() throws Exception {
        Socket eveSocket = open(eve);
        Socket miaSocket = open(mia);
        Socket tomSocket = open(tom);

        // Eve guesses the chat id, a missing chat, and a body that is not JSON
        eveSocket.send("{\"chatId\":" + chat + "}");
        eveSocket.send("{\"chatId\":999999999}");
        eveSocket.send("not json");

        // nobody hears it, including Mia, whom Eve is connected to
        assertThat(nothing(tomSocket)).isTrue();
        assertThat(nothing(miaSocket)).isTrue();
        assertThat(nothing(eveSocket)).isTrue();
    }

    @Test
    void afterADisconnectTypingStops() throws Exception {
        Socket miaSocket = open(mia);
        Socket tomSocket = open(tom);
        mockMvc.perform(delete("/connections/" + mia).header("Authorization", bearer(tom)))
                .andExpect(status().isNoContent());

        miaSocket.send("{\"chatId\":" + chat + "}");

        assertThat(nothing(tomSocket)).isTrue();
    }

    @Test
    void anUnreadableFrameDoesNotBreakTheSocket() throws Exception {
        Socket miaSocket = open(mia);
        Socket tomSocket = open(tom);

        miaSocket.send("not json");
        miaSocket.send("{\"chatId\":" + chat + "}");

        assertThat((Boolean) JsonPath.read(next(tomSocket), "$.typing")).isTrue();
    }

    // ---- helpers ----

    /** One user's socket: what they send, and their /user/queue/typing inbox. */
    record Socket(StompSession session, BlockingQueue<String> inbox) {

        void send(String json) {
            StompHeaders headers = new StompHeaders();
            headers.setDestination("/app/typing");
            headers.setContentType(MimeTypeUtils.APPLICATION_JSON);
            session.send(headers, json);
        }
    }

    Socket open(long userId) throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", bearer(userId));
        StompSession session = client.connectAsync("ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() { })
                .get(5, TimeUnit.SECONDS);
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        session.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders frameHeaders) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders frameHeaders, Object payload) {
                inbox.add((String) payload);
            }
        });
        Thread.sleep(300); // subscriptions are registered asynchronously
        return new Socket(session, inbox);
    }

    static String next(Socket socket) throws InterruptedException {
        String payload = socket.inbox().poll(5, TimeUnit.SECONDS);
        assertThat(payload).as("expected a typing push within 5 s").isNotNull();
        return payload;
    }

    static boolean nothing(Socket socket) throws InterruptedException {
        return socket.inbox().poll(500, TimeUnit.MILLISECONDS) == null;
    }

    void connect(long requester, long addressee) {
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, 'ACCEPTED')", requester, addressee);
    }

    String bearer(long userId) {
        return "Bearer " + jwtService.createToken(userId);
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }
}
