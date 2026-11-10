package com.quitters.connection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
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

// A -> B and B -> A at the same moment must end as one accepted connection, not an error.
// Not @Transactional: the two requests run on their own threads and really commit,
// so the test users are deleted after each run instead.
@SpringBootTest
class MutualRequestRaceTest {

    @Autowired
    ConnectionService connectionService;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        // connections and recommendations are removed by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@race.test'");
    }

    @RepeatedTest(10)
    void bothAskAtOnce() throws Exception {
        long mia = createUser("mia@race.test");
        long tom = createUser("tom@race.test");
        recommend(mia, tom);
        recommend(tom, mia);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<?> miaAsks = pool.submit(() -> {
            start.await();
            connectionService.sendRequest(mia, tom);
            return null;
        });
        Future<?> tomAsks = pool.submit(() -> {
            start.await();
            connectionService.sendRequest(tom, mia);
            return null;
        });
        start.countDown(); // release both threads together
        miaAsks.get(10, TimeUnit.SECONDS); // throws if either request failed
        tomAsks.get(10, TimeUnit.SECONDS);
        pool.shutdown();

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT status FROM connections WHERE requester_id IN (?, ?)", mia, tom);
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().get("status")).isEqualTo("ACCEPTED");
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }

    void recommend(long user, long recommended) {
        jdbc.update("INSERT INTO recommendations (user_id, recommended_user_id, score)"
                + " VALUES (?, ?, 80)", user, recommended);
    }
}
