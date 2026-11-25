package com.quitters.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.quitters.TestUsers;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

// @Transactional: every test is rolled back, so no test rows stay in the database
@SpringBootTest
@Transactional
class AccessServiceTest {

    @Autowired
    AccessService accessService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    long mia;
    long tom;

    @BeforeEach
    void createUsers() {
        mia = createUser("mia@access.test");
        tom = createUser("tom@access.test");
    }

    @Test
    void strangersCannotSeeEachOther() {
        assertThat(accessService.canView(mia, tom)).isFalse();
        assertThat(accessService.canView(tom, mia)).isFalse();
    }

    @Test
    void userCanSeeThemself() {
        assertThat(accessService.canView(mia, mia)).isTrue();
    }

    @Test
    void recommendedUserIsVisibleToWhoeverGotTheRecommendation() {
        jdbc.update("INSERT INTO recommendations (user_id, recommended_user_id, score)"
                + " VALUES (?, ?, 80)", mia, tom);
        assertThat(accessService.canView(mia, tom)).isTrue();
        assertThat(accessService.canView(tom, mia)).isFalse();
    }

    @Test
    void aStoredRecommendationCountsOnlyWhileTheyStillMatch() {
        jdbc.update("INSERT INTO recommendations (user_id, recommended_user_id, score)"
                + " VALUES (?, ?, 65)", mia, tom);
        assertThat(accessService.canView(mia, tom)).isTrue();
        // Tom moves to Tartu; Mia has not refreshed Discover, so her row is still there
        jdbc.update("UPDATE bios SET city_id = (SELECT id FROM cities WHERE name = 'Tartu')"
                + " WHERE user_id = ?", tom);
        entityManager.clear(); // a new request starts without the bios loaded above
        assertThat(accessService.canView(mia, tom)).isFalse();
    }

    @Test
    void pendingRequestWorksBothWays() {
        connect(mia, tom, "PENDING");
        assertThat(accessService.canView(mia, tom)).isTrue();
        assertThat(accessService.canView(tom, mia)).isTrue();
    }

    @Test
    void connectedUsersSeeEachOther() {
        connect(tom, mia, "ACCEPTED");
        assertThat(accessService.canView(mia, tom)).isTrue();
        assertThat(accessService.canView(tom, mia)).isTrue();
    }

    long createUser(String email) {
        return TestUsers.matching(jdbc, email); // a recommendation row must still match
    }

    void connect(long requester, long addressee, String status) {
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, ?)", requester, addressee, status);
    }
}
