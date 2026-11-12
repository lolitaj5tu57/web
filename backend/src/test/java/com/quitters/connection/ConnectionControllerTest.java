package com.quitters.connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quitters.auth.JwtService;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

// @Transactional: every test is rolled back, so no test rows stay in the database
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ConnectionControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    long mia;
    long tom;

    @BeforeEach
    void createUsers() {
        mia = createUser("mia@connection.test");
        tom = createUser("tom@connection.test");
    }

    @Test
    void needsLogin() throws Exception {
        mockMvc.perform(get("/connections")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/connection-requests/" + tom))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cannotAskSomeoneWhoWasNotRecommended() throws Exception {
        send(mia, tom).andExpect(status().isNotFound());
        assertIncoming(tom, "[]");
    }

    @Test
    void cannotAskYourself() throws Exception {
        // the database never recommends you to yourself, so this is a 404 like any stranger
        send(mia, mia).andExpect(status().isNotFound());
    }

    @Test
    void requestShowsUpForTheOtherUserOnly() throws Exception {
        recommend(mia, tom);
        send(mia, tom).andExpect(status().isNoContent());

        assertIncoming(tom, "[{\"id\":" + mia + "}]");
        assertIncoming(mia, "[]");
        assertConnections(mia, "[]");
        assertConnections(tom, "[]");
    }

    @Test
    void askingTwiceKeepsOneRequest() throws Exception {
        recommend(mia, tom);
        send(mia, tom).andExpect(status().isNoContent());
        send(mia, tom).andExpect(status().isNoContent());
        assertIncoming(tom, "[{\"id\":" + mia + "}]");
    }

    @Test
    void acceptConnectsBothUsers() throws Exception {
        recommend(mia, tom);
        send(mia, tom);

        as(tom, post("/connection-requests/" + mia + "/accept"))
                .andExpect(status().isNoContent());

        assertIncoming(tom, "[]");
        assertConnections(mia, "[{\"id\":" + tom + "}]");
        assertConnections(tom, "[{\"id\":" + mia + "}]");
    }

    @Test
    void senderCannotAcceptTheirOwnRequest() throws Exception {
        recommend(mia, tom);
        send(mia, tom);
        as(mia, post("/connection-requests/" + tom + "/accept"))
                .andExpect(status().isNotFound());
        assertConnections(mia, "[]");
    }

    @Test
    void acceptingAMissingRequestIs404() throws Exception {
        as(tom, post("/connection-requests/" + mia + "/accept"))
                .andExpect(status().isNotFound());
    }

    @Test
    void mutualRequestConnectsRightAway() throws Exception {
        recommend(mia, tom);
        recommend(tom, mia);
        send(mia, tom);
        send(tom, mia).andExpect(status().isNoContent());

        assertIncoming(mia, "[]");
        assertIncoming(tom, "[]");
        assertConnections(mia, "[{\"id\":" + tom + "}]");
        assertConnections(tom, "[{\"id\":" + mia + "}]");
    }

    @Test
    void dismissRemovesTheRequest() throws Exception {
        recommend(mia, tom);
        send(mia, tom);

        as(tom, post("/connection-requests/" + mia + "/dismiss"))
                .andExpect(status().isNoContent());
        assertIncoming(tom, "[]");
        assertConnections(tom, "[]");

        // gone, so a second dismiss has nothing to remove
        as(tom, post("/connection-requests/" + mia + "/dismiss"))
                .andExpect(status().isNotFound());
    }

    @Test
    void dismissMeansTheyNeverSeeEachOtherAgain() throws Exception {
        recommend(mia, tom);
        recommend(tom, mia);
        send(mia, tom);

        as(tom, post("/connection-requests/" + mia + "/dismiss"));

        assertDismissals("tom dismissed mia", tom, mia);
        assertNoRecommendationsBetween(mia, tom);
        // no longer recommended, so mia cannot ask again (and tom cannot ask mia)
        send(mia, tom).andExpect(status().isNotFound());
        send(tom, mia).andExpect(status().isNotFound());
        assertIncoming(tom, "[]");
    }

    @Test
    void eitherUserCanDisconnect() throws Exception {
        recommend(mia, tom);
        send(mia, tom);
        as(tom, post("/connection-requests/" + mia + "/accept"));

        // tom accepted mia's request, and tom can still end it
        as(tom, delete("/connections/" + mia)).andExpect(status().isNoContent());
        assertConnections(mia, "[]");
        assertConnections(tom, "[]");
    }

    @Test
    void disconnectIsRecordedAsADismissalByWhoeverDisconnected() throws Exception {
        recommend(mia, tom);
        recommend(tom, mia);
        send(mia, tom);
        as(tom, post("/connection-requests/" + mia + "/accept"));

        as(mia, delete("/connections/" + tom)).andExpect(status().isNoContent());

        assertDismissals("mia disconnected, so the dismissal is mia's", mia, tom);
        assertNoRecommendationsBetween(mia, tom);
        send(tom, mia).andExpect(status().isNotFound());
    }

    @Test
    void disconnectNeedsAConnection() throws Exception {
        as(mia, delete("/connections/" + tom)).andExpect(status().isNotFound());

        // a pending request is not a connection either
        recommend(mia, tom);
        send(mia, tom);
        as(mia, delete("/connections/" + tom)).andExpect(status().isNotFound());
        assertIncoming(tom, "[{\"id\":" + mia + "}]");
    }

    @Test
    void askingSomeoneYouAreConnectedToChangesNothing() throws Exception {
        recommend(mia, tom);
        send(mia, tom);
        as(tom, post("/connection-requests/" + mia + "/accept"));

        send(mia, tom).andExpect(status().isNoContent());
        assertConnections(mia, "[{\"id\":" + tom + "}]");
        assertIncoming(tom, "[]");
    }

    ResultActions send(long from, long to) throws Exception {
        return as(from, post("/connection-requests/" + to));
    }

    void assertIncoming(long user, String json) throws Exception {
        as(user, get("/connection-requests")).andExpect(status().isOk())
                .andExpect(content().json(json, true));
    }

    void assertConnections(long user, String json) throws Exception {
        as(user, get("/connections")).andExpect(status().isOk())
                .andExpect(content().json(json, true));
    }

    ResultActions as(long userId, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .header("Authorization", "Bearer " + jwtService.createToken(userId)));
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }

    /** Exactly one dismissal between the two users, and it is from -> to. */
    void assertDismissals(String why, long from, long to) {
        entityManager.flush(); // the test never commits, so write pending changes before SQL
        List<String> rows = jdbc.queryForList("SELECT user_id || '->' || dismissed_user_id"
                + " FROM dismissals WHERE user_id IN (?, ?)", String.class, from, to);
        assertEquals(List.of(from + "->" + to), rows, why);
    }

    void assertNoRecommendationsBetween(long a, long b) {
        entityManager.flush();
        Integer count = jdbc.queryForObject("SELECT count(*) FROM recommendations"
                        + " WHERE user_id IN (?, ?) AND recommended_user_id IN (?, ?)",
                Integer.class, a, b, a, b);
        assertEquals(0, count);
    }

    void recommend(long user, long recommended) {
        jdbc.update("INSERT INTO recommendations (user_id, recommended_user_id, score)"
                + " VALUES (?, ?, 80)", user, recommended);
    }
}
