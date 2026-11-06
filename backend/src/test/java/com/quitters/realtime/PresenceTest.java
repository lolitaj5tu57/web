package com.quitters.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

// real server on a random port, with the online-status bonus switched on.
// Not @Transactional: the WebSocket runs on other threads and must see the rows,
// so the test users are deleted after each test instead.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.online-status=true")
@AutoConfigureMockMvc
class PresenceTest {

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
    long stranger;

    PresenceTest() {
        // pushes arrive as application/json; read them as plain text so we can compare strings
        client.setMessageConverter(new StringMessageConverter() {
            @Override
            protected boolean supportsMimeType(MessageHeaders headers) {
                return true;
            }
        });
    }

    @BeforeEach
    void createUsers() {
        mia = createUser("mia@presence.test");
        tom = createUser("tom@presence.test");
        stranger = createUser("stranger@presence.test");
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, 'ACCEPTED')", mia, tom);
    }

    @AfterEach
    void cleanUp() {
        client.stop();
        // connections are removed by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@presence.test'");
    }

    @Test
    void strangerGets404() throws Exception {
        mockMvc.perform(get("/users/" + tom + "/presence")
                        .header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    void presenceNeedsLogin() throws Exception {
        mockMvc.perform(get("/users/" + tom + "/presence"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void connectionSeesOnlineWhileSocketIsOpen() throws Exception {
        assertPresence(mia, tom, false);

        StompSession tomTab = connect(tom);
        assertPresence(mia, tom, true);

        tomTab.disconnect();
        waitUntilOffline(tom);
        assertPresence(mia, tom, false);
    }

    @Test
    void closingOneOfTwoTabsKeepsUserOnline() throws Exception {
        StompSession tab1 = connect(tom);
        StompSession tab2 = connect(tom);
        tab1.disconnect();
        Thread.sleep(300); // give the server time to handle the close
        assertPresence(mia, tom, true);

        tab2.disconnect();
        waitUntilOffline(tom);
    }

    @Test
    void changesArePushedToConnectionsOnly() throws Exception {
        BlockingQueue<String> miaInbox = subscribe(connect(mia), "/user/queue/presence");
        BlockingQueue<String> strangerInbox = subscribe(connect(stranger), "/user/queue/presence");
        Thread.sleep(300); // subscriptions are registered asynchronously

        StompSession tomTab = connect(tom);
        assertThat(miaInbox.poll(5, TimeUnit.SECONDS))
                .isEqualTo("{\"id\":" + tom + ",\"online\":true}");

        tomTab.disconnect();
        assertThat(miaInbox.poll(5, TimeUnit.SECONDS))
                .isEqualTo("{\"id\":" + tom + ",\"online\":false}");

        assertThat(strangerInbox.poll(300, TimeUnit.MILLISECONDS)).isNull();
    }

    void assertPresence(long viewer, long target, boolean online) throws Exception {
        mockMvc.perform(get("/users/" + target + "/presence")
                        .header("Authorization", bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(target))
                .andExpect(jsonPath("$.online").value(online));
    }

    // the server handles a closed socket asynchronously, so retry for a moment
    void waitUntilOffline(long userId) throws Exception {
        for (int i = 0; i < 50; i++) {
            String body = mockMvc.perform(get("/users/" + userId + "/presence")
                            .header("Authorization", bearer(userId)))
                    .andReturn().getResponse().getContentAsString();
            if (body.contains("\"online\":false")) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("user " + userId + " is still online");
    }

    StompSession connect(long userId) throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", bearer(userId));
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(),
                headers, new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
    }

    BlockingQueue<String> subscribe(StompSession session, String destination) {
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                inbox.add((String) payload);
            }
        });
        return inbox;
    }

    String bearer(long userId) {
        return "Bearer " + jwtService.createToken(userId);
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }
}
