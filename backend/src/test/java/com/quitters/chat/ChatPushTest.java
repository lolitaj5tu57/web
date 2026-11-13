package com.quitters.chat;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

// Real server on a random port: the REST calls (MockMvc) commit, and the pushes
// arrive over real WebSockets. Not @Transactional, because a rolled-back test would
// never commit and so never push; the test users are deleted after each test instead.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class ChatPushTest {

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

    ChatPushTest() {
        // pushes arrive as application/json; read them as plain text
        client.setMessageConverter(new StringMessageConverter() {
            @Override
            protected boolean supportsMimeType(MessageHeaders headers) {
                return true;
            }
        });
    }

    @BeforeEach
    void createChat() throws Exception {
        mia = createUser("mia@push.test");
        tom = createUser("tom@push.test");
        eve = createUser("eve@push.test");
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, 'ACCEPTED')", mia, tom);
        String body = as(mia, post("/chats/with/" + tom))
                .andReturn().getResponse().getContentAsString();
        chat = ((Number) JsonPath.read(body, "$.chatId")).longValue();
    }

    @AfterEach
    void cleanUp() {
        client.stop();
        // connections, chats and messages are removed by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@push.test'");
    }

    @Test
    void newMessageReachesBothUsersRightAway() throws Exception {
        BlockingQueue<String> tomMessages = subscribe(tom, "/user/queue/messages");
        BlockingQueue<String> miaMessages = subscribe(mia, "/user/queue/messages");
        waitForSubscriptions();

        send(mia, "day 1, no snooze").andExpect(status().isCreated());

        String toTom = next(tomMessages);
        assertThat((String) JsonPath.read(toTom, "$.content")).isEqualTo("day 1, no snooze");
        assertThat(((Number) JsonPath.read(toTom, "$.senderId")).longValue()).isEqualTo(mia);
        assertThat(((Number) JsonPath.read(toTom, "$.chatId")).longValue()).isEqualTo(chat);
        // the sender gets it too, for their other open tabs
        assertThat(next(miaMessages)).isEqualTo(toTom);
    }

    @Test
    void recipientGetsTheChatRowAndTheUnreadIcon() throws Exception {
        BlockingQueue<String> tomChats = subscribe(tom, "/user/queue/chats");
        BlockingQueue<String> tomUnread = subscribe(tom, "/user/queue/unread");
        BlockingQueue<String> miaChats = subscribe(mia, "/user/queue/chats");
        BlockingQueue<String> miaUnread = subscribe(mia, "/user/queue/unread");
        waitForSubscriptions();

        send(mia, "first");
        send(mia, "second");

        assertThat(next(tomUnread)).isEqualTo("{\"total\":1}");
        assertThat(next(tomUnread)).isEqualTo("{\"total\":2}");
        next(tomChats);
        String tomRow = next(tomChats);
        assertThat(((Number) JsonPath.read(tomRow, "$.chatId")).longValue()).isEqualTo(chat);
        assertThat(((Number) JsonPath.read(tomRow, "$.otherUserId")).longValue()).isEqualTo(mia);
        assertThat((String) JsonPath.read(tomRow, "$.preview")).isEqualTo("second");
        assertThat((Integer) JsonPath.read(tomRow, "$.unreadCount")).isEqualTo(2);

        // mia's list moves too, but her own messages are never unread for her
        next(miaChats);
        assertThat((Integer) JsonPath.read(next(miaChats), "$.unreadCount")).isZero();
        assertThat(miaUnread.poll(300, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void readingPushesTheNewTotalToTheReaderOnly() throws Exception {
        send(mia, "you up?");
        BlockingQueue<String> tomChats = subscribe(tom, "/user/queue/chats");
        BlockingQueue<String> tomUnread = subscribe(tom, "/user/queue/unread");
        BlockingQueue<String> miaUnread = subscribe(mia, "/user/queue/unread");
        waitForSubscriptions();

        as(tom, post("/chats/" + chat + "/read")).andExpect(status().isNoContent());

        assertThat(next(tomUnread)).isEqualTo("{\"total\":0}");
        assertThat((Integer) JsonPath.read(next(tomChats), "$.unreadCount")).isZero();
        assertThat(miaUnread.poll(300, TimeUnit.MILLISECONDS)).isNull();

        // nothing left to read: no push
        as(tom, post("/chats/" + chat + "/read")).andExpect(status().isNoContent());
        assertThat(tomUnread.poll(300, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void outsidersAndRejectedMessagesPushNothing() throws Exception {
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, 'ACCEPTED')", mia, eve);
        BlockingQueue<String> eveMessages = subscribe(eve, "/user/queue/messages");
        BlockingQueue<String> tomMessages = subscribe(tom, "/user/queue/messages");
        waitForSubscriptions();

        // eve is not in the mia-tom chat: 404, and nothing reaches tom
        send(eve, "let me in").andExpect(status().isNotFound());
        // an invalid message is rejected before saving: nothing is pushed either
        send(mia, " ").andExpect(status().isBadRequest());
        send(mia, "just us");

        assertThat((String) JsonPath.read(next(tomMessages), "$.content")).isEqualTo("just us");
        assertThat(tomMessages.poll(300, TimeUnit.MILLISECONDS)).isNull();
        assertThat(eveMessages.poll(300, TimeUnit.MILLISECONDS)).isNull();
    }

    // ---- helpers ----

    ResultActions send(long from, String text) throws Exception {
        return as(from, post("/chats/" + chat + "/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + text + "\"}"));
    }

    ResultActions as(long userId, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", bearer(userId)));
    }

    BlockingQueue<String> subscribe(long userId, String destination) throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", bearer(userId));
        StompSession session = client.connectAsync("ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() { })
                .get(5, TimeUnit.SECONDS);
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders frameHeaders) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders frameHeaders, Object payload) {
                inbox.add((String) payload);
            }
        });
        return inbox;
    }

    static void waitForSubscriptions() throws InterruptedException {
        Thread.sleep(300); // subscriptions are registered asynchronously
    }

    static String next(BlockingQueue<String> inbox) throws InterruptedException {
        String payload = inbox.poll(5, TimeUnit.SECONDS);
        assertThat(payload).as("expected a push within 5 s").isNotNull();
        return payload;
    }

    String bearer(long userId) {
        return "Bearer " + jwtService.createToken(userId);
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }
}
