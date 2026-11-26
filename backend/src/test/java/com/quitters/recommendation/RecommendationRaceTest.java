package com.quitters.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// Two tabs load Discover at the same moment: both replace Mia's stored list.
// Without the row lock, both insert the same rows and one fails on the primary key.
// Not @Transactional: the two calls run on their own threads and really commit.
@SpringBootTest
class RecommendationRaceTest {

    @Autowired
    RecommendationService recommendationService;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        // bios and recommendations are removed by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@engine-race.test'");
    }

    @RepeatedTest(10)
    void twoTabsRefreshAtOnce() throws Exception {
        long mia = user("mia", "DOOMSCROLLING,COUCH_POTATOING", "", "EARLY_BIRD");
        long jonas = user("jonas", "PROCRASTINATION", "DOOMSCROLLING,COUCH_POTATOING", "EARLY_BIRD");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<List<Long>> tab1 = pool.submit(() -> {
            start.await();
            return recommendationService.recommend(mia);
        });
        Future<List<Long>> tab2 = pool.submit(() -> {
            start.await();
            return recommendationService.recommend(mia);
        });
        start.countDown(); // release both threads together
        assertThat(tab1.get(10, TimeUnit.SECONDS)).containsExactly(jonas); // throws if failed
        assertThat(tab2.get(10, TimeUnit.SECONDS)).containsExactly(jonas);
        pool.shutdown();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendations WHERE user_id = ?",
                Integer.class, mia)).isEqualTo(1);
    }

    long user(String name, String struggles, String beaten, String chronotype) {
        long id = jdbc.queryForObject("INSERT INTO users (email, password_hash, name)"
                + " VALUES (?, 'x', ?) RETURNING id", Long.class, name + "@engine-race.test", name);
        jdbc.update("INSERT INTO bios (user_id, city_id, struggles, beaten, instead, chronotype,"
                        + " check_in_styles, tone) VALUES (?, (SELECT id FROM cities"
                        + " WHERE name = 'Tallinn'), ?::text[], ?::text[], '{JIGSAW_PUZZLES}', ?,"
                        + " '{DAILY_TEXTS}', 'GENTLE_CHEERLEADER')",
                id, "{" + struggles + "}", "{" + beaten + "}", chronotype);
        // Keep this pair within range of each other and away from the demo profiles.
        jdbc.update("INSERT INTO user_locations (user_id, location)"
                + " VALUES (?, ST_SetSRID(ST_MakePoint(0, -90), 4326)::geography)", id);
        return id;
    }
}
