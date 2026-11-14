package com.quitters.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.quitters.auth.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

// @Transactional: every test is rolled back, so no test rows stay in the database
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChatControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    long mia;
    long tom;
    long eve;

    @BeforeEach
    void createUsers() {
        mia = createUser("mia@chat.test");
        tom = createUser("tom@chat.test");
        eve = createUser("eve@chat.test");
    }

    @Test
    void needsLogin() throws Exception {
        mockMvc.perform(get("/chats")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/chats/with/" + tom)).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyConnectedUsersCanStartAChat() throws Exception {
        as(mia, post("/chats/with/" + tom)).andExpect(status().isNotFound());

        // a pending request is not enough
        connection(mia, tom, "PENDING");
        as(mia, post("/chats/with/" + tom)).andExpect(status().isNotFound());

        // and nobody can chat with themselves
        as(mia, post("/chats/with/" + mia)).andExpect(status().isNotFound());
    }

    @Test
    void openingAgainResumesTheSameChat() throws Exception {
        connect(mia, tom);
        long chat = openChat(mia, tom);

        assertEquals(chat, openChat(mia, tom));
        assertEquals(chat, openChat(tom, mia)); // from either side
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM chats WHERE user_a_id IN (?, ?)", Integer.class, mia, tom));
    }

    @Test
    void sentMessagesShowUpNewestFirst() throws Exception {
        connect(mia, tom);
        long chat = openChat(mia, tom);

        send(mia, chat, "Morning check-in: no cigarette yet")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.chatId").value(chat))
                .andExpect(jsonPath("$.senderId").value(mia))
                .andExpect(jsonPath("$.content").value("Morning check-in: no cigarette yet"))
                .andExpect(jsonPath("$.createdAt").isString());
        send(tom, chat, "Nice, keep going!").andExpect(status().isCreated());

        as(tom, get("/chats/" + chat + "/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].content").value("Nice, keep going!"))
                .andExpect(jsonPath("$.messages[0].senderId").value(tom))
                .andExpect(jsonPath("$.messages[1].senderId").value(mia))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void historyComesInPagesOf30() throws Exception {
        connect(mia, tom);
        long chat = openChat(mia, tom);
        for (int i = 1; i <= 35; i++) {
            send(i % 2 == 0 ? mia : tom, chat, "message " + i);
        }

        String firstPage = as(mia, get("/chats/" + chat + "/messages"))
                .andExpect(jsonPath("$.messages.length()").value(30))
                .andExpect(jsonPath("$.messages[0].content").value("message 35"))
                .andExpect(jsonPath("$.messages[29].content").value("message 6"))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn().getResponse().getContentAsString();
        long oldestShown = ((Number) JsonPath.read(firstPage, "$.messages[29].id")).longValue();

        as(mia, get("/chats/" + chat + "/messages?before=" + oldestShown))
                .andExpect(jsonPath("$.messages.length()").value(5))
                .andExpect(jsonPath("$.messages[0].content").value("message 5"))
                .andExpect(jsonPath("$.messages[4].content").value("message 1"))
                .andExpect(jsonPath("$.hasMore").value(false));

        // limit is capped at 50 and at least 1
        as(mia, get("/chats/" + chat + "/messages?limit=2"))
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.hasMore").value(true));
        as(mia, get("/chats/" + chat + "/messages?limit=500"))
                .andExpect(jsonPath("$.messages.length()").value(35));
        as(mia, get("/chats/" + chat + "/messages?limit=0"))
                .andExpect(jsonPath("$.messages.length()").value(1));
    }

    @Test
    void cursorFromAnotherChatIs404() throws Exception {
        connect(mia, tom);
        connect(mia, eve);
        long withTom = openChat(mia, tom);
        long withEve = openChat(mia, eve);
        String sent = send(mia, withEve, "hi eve").andReturn().getResponse()
                .getContentAsString();
        long eveMessage = ((Number) JsonPath.read(sent, "$.id")).longValue();

        as(mia, get("/chats/" + withTom + "/messages?before=" + eveMessage))
                .andExpect(status().isNotFound());
    }

    @Test
    void someoneOutsideTheChatGets404Everywhere() throws Exception {
        connect(mia, tom);
        connect(mia, eve); // eve knows mia, but is not in the mia-tom chat
        long chat = openChat(mia, tom);
        send(mia, chat, "just between us");

        as(eve, get("/chats/" + chat + "/messages")).andExpect(status().isNotFound());
        send(eve, chat, "hello?").andExpect(status().isNotFound());
        as(eve, post("/chats/" + chat + "/read")).andExpect(status().isNotFound());
        as(mia, get("/chats/999999999/messages")).andExpect(status().isNotFound());
    }

    @Test
    void unreadCountsOnlyTheOtherUsersMessagesUntilRead() throws Exception {
        connect(mia, tom);
        long chat = openChat(mia, tom);
        send(tom, chat, "day 3, still clean");
        send(tom, chat, "you?");
        send(mia, chat, "day 2 here");

        assertUnread(mia, 2);
        assertUnread(tom, 1);
        as(mia, get("/chats"))
                .andExpect(jsonPath("$[0].chatId").value(chat))
                .andExpect(jsonPath("$[0].otherUserId").value(tom))
                .andExpect(jsonPath("$[0].preview").value("day 2 here"))
                .andExpect(jsonPath("$[0].unreadCount").value(2))
                .andExpect(jsonPath("$[0].lastMessageAt").isString());

        as(mia, post("/chats/" + chat + "/read")).andExpect(status().isNoContent());
        assertUnread(mia, 0);
        assertUnread(tom, 1); // reading my side does not touch theirs
    }

    @Test
    void chatListHasTheLatestMessageFirst() throws Exception {
        connect(mia, tom);
        connect(mia, eve);
        long withTom = openChat(mia, tom);
        long withEve = openChat(mia, eve);
        send(mia, withTom, "first");
        send(mia, withEve, "second");

        as(mia, get("/chats"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].chatId").value(withEve))
                .andExpect(jsonPath("$[1].chatId").value(withTom));

        send(mia, withTom, "third");
        as(mia, get("/chats"))
                .andExpect(jsonPath("$[0].chatId").value(withTom));
    }

    @Test
    void disconnectClosesTheChatButKeepsTheMessages() throws Exception {
        connect(mia, tom);
        long chat = openChat(mia, tom);
        send(tom, chat, "see you tomorrow");

        as(mia, delete("/connections/" + tom)).andExpect(status().isNoContent());

        as(mia, get("/chats")).andExpect(content().json("[]", true));
        as(tom, get("/chats")).andExpect(content().json("[]", true));
        assertUnread(mia, 0); // a closed chat does not keep the icon lit
        as(mia, get("/chats/" + chat + "/messages")).andExpect(status().isNotFound());
        send(tom, chat, "hello?").andExpect(status().isNotFound());
        as(mia, post("/chats/with/" + tom)).andExpect(status().isNotFound());
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM messages WHERE chat_id = ?", Integer.class, chat));
    }

    @Test
    void messageMustBe1To1000Characters() throws Exception {
        connect(mia, tom);
        long chat = openChat(mia, tom);

        send(mia, chat, "   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
        send(mia, chat, "x".repeat(1001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
        send(mia, chat, "x".repeat(1000)).andExpect(status().isCreated());
    }

    // ---- helpers ----

    long openChat(long me, long them) throws Exception {
        String body = as(me, post("/chats/with/" + them))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.chatId")).longValue();
    }

    ResultActions send(long from, long chat, String text) throws Exception {
        String json = "{\"content\":" + quote(text) + "}";
        return as(from, post("/chats/" + chat + "/messages")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    void assertUnread(long user, long total) throws Exception {
        as(user, get("/chats/unread")).andExpect(status().isOk())
                .andExpect(content().json("{\"total\":" + total + "}", true));
    }

    ResultActions as(long userId, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .header("Authorization", "Bearer " + jwtService.createToken(userId)));
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }

    void connect(long a, long b) {
        connection(a, b, "ACCEPTED");
    }

    void connection(long requester, long addressee, String status) {
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, ?)", requester, addressee, status);
    }

    static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
