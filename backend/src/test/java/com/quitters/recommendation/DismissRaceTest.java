package com.quitters.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;

import com.quitters.connection.ConnectionRepository;
import com.quitters.connection.ConnectionService;
import com.quitters.exception.ApiException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

// Mia dismisses Jonas while something about the two of them is half done in another
// thread: a refresh of either list, or Jonas sending Mia a request.
// The other thread is paused at its write, after it has read the old state, and the
// dismissal runs in the gap. Without the pair lock the dismissal finishes in the gap and the
// paused write brings Jonas back; with it the dismissal waits for the other thread, then wins.
// Not @Transactional: the threads really commit.
@SpringBootTest
class DismissRaceTest {

    @Autowired
    RecommendationService recommendationService;

    @Autowired
    ConnectionService connectionService;

    @Autowired
    RecommendationRepository recommendations;

    @Autowired
    ConnectionRepository connections;

    @Autowired
    JdbcTemplate jdbc;

    // wraps the two real repositories in Mockito mocks that pass every call through,
    // so a test can put a pause in front of one method (Mockito cannot spy the
    // Spring Data proxies directly)
    @TestConfiguration
    static class PausableRepositories {

        static RecommendationRepository realRecommendations;
        static ConnectionRepository realConnections;

        @Bean
        static BeanPostProcessor wrapRepositories() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String name) {
                    if (bean instanceof RecommendationRepository real) {
                        realRecommendations = real;
                        return mock(RecommendationRepository.class,
                                AdditionalAnswers.delegatesTo(real));
                    }
                    if (bean instanceof ConnectionRepository real) {
                        realConnections = real;
                        return mock(ConnectionRepository.class, AdditionalAnswers.delegatesTo(real));
                    }
                    return bean;
                }
            };
        }
    }

    final ExecutorService pool = Executors.newFixedThreadPool(2);
    final CountDownLatch paused = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);

    long mia;
    long jonas;

    @BeforeEach
    void miaAndJonasAreRecommendedToEachOther() {
        mia = user("mia", "DOOMSCROLLING,COUCH_POTATOING", "");
        jonas = user("jonas", "PROCRASTINATION", "DOOMSCROLLING,COUCH_POTATOING");
        assertThat(recommendationService.recommend(mia)).containsExactly(jonas);
        assertThat(recommendationService.recommend(jonas)).containsExactly(mia);
    }

    @AfterEach
    void cleanUp() {
        release.countDown();
        pool.shutdownNow();
        reset(recommendations, connections); // back to passing everything through
        // bios, recommendations, connections and dismissals go by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@dismiss-race.test'");
    }

    @Test
    void dismissDuringTheOtherUsersRefresh() throws Exception {
        // Jonas's refresh has found Mia and is about to replace his stored list
        doAnswer(call -> {
            if (call.getArgument(0).equals(jonas)) {
                pause();
            }
            return PausableRepositories.realRecommendations.deleteAllForUser(jonas);
        }).when(recommendations).deleteAllForUser(anyLong());
        Future<?> refresh = pool.submit(() -> recommendationService.recommend(jonas));

        dismissInTheGap(refresh);

        assertNeverSeenAgain();
        assertThat(recommendationService.recommend(jonas)).doesNotContain(mia);
    }

    @Test
    void dismissDuringMyOwnRefresh() throws Exception {
        // another tab of Mia's has found Jonas and is about to replace her stored list
        doAnswer(call -> {
            if (call.getArgument(0).equals(mia)) {
                pause();
            }
            return PausableRepositories.realRecommendations.deleteAllForUser(mia);
        }).when(recommendations).deleteAllForUser(anyLong());
        Future<?> refresh = pool.submit(() -> recommendationService.recommend(mia));

        dismissInTheGap(refresh);

        assertNeverSeenAgain();
    }

    @Test
    void dismissWhileTheOtherUserSendsARequest() throws Exception {
        // Jonas has checked that Mia is in his list and is about to save the request
        doAnswer(call -> {
            pause();
            return PausableRepositories.realConnections.saveAndFlush(call.getArgument(0));
        }).when(connections).saveAndFlush(any());
        Future<?> request = pool.submit(() -> {
            connectionService.sendRequest(jonas, mia);
            return null;
        });

        dismissInTheGap(request);

        assertNeverSeenAgain();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM connections"
                        + " WHERE requester_id IN (?, ?) AND addressee_id IN (?, ?)",
                Integer.class, mia, jonas, mia, jonas)).isZero();
        assertThatThrownBy(() -> connectionService.sendRequest(jonas, mia))
                .isInstanceOf(ApiException.class);
    }

    void dismissInTheGap(Future<?> other) throws Exception {
        assertThat(paused.await(10, TimeUnit.SECONDS)).isTrue();
        Future<?> dismiss = pool.submit(() -> {
            recommendationService.dismiss(mia, jonas);
            return null;
        });
        try {
            dismiss.get(1, TimeUnit.SECONDS); // without the lock it gets through right away
        } catch (TimeoutException waitingForTheLock) {
            // with the lock it waits for the other thread to commit
        }
        release.countDown();
        other.get(10, TimeUnit.SECONDS);
        dismiss.get(10, TimeUnit.SECONDS);
    }

    void pause() throws InterruptedException {
        paused.countDown();
        release.await(10, TimeUnit.SECONDS);
    }

    void assertNeverSeenAgain() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dismissals"
                        + " WHERE user_id = ? AND dismissed_user_id = ?",
                Integer.class, mia, jonas)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM recommendations WHERE user_id = " + jonas
                + " AND recommended_user_id = " + mia)).isZero();
        assertThat(count("SELECT count(*) FROM recommendations WHERE user_id = " + mia
                + " AND recommended_user_id = " + jonas)).isZero();
    }

    int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    long user(String name, String struggles, String beaten) {
        long id = jdbc.queryForObject("INSERT INTO users (email, password_hash, name)"
                + " VALUES (?, 'x', ?) RETURNING id", Long.class, name + "@dismiss-race.test", name);
        jdbc.update("INSERT INTO bios (user_id, city_id, struggles, beaten, instead, chronotype,"
                        + " check_in_styles, tone) VALUES (?, (SELECT id FROM cities"
                        + " WHERE name = 'Tallinn'), ?::text[], ?::text[], '{JIGSAW_PUZZLES}',"
                        + " 'EARLY_BIRD', '{DAILY_TEXTS}', 'GENTLE_CHEERLEADER')",
                id, "{" + struggles + "}", "{" + beaten + "}");
        // Keep this pair within range of each other and away from the demo profiles.
        jdbc.update("INSERT INTO user_locations (user_id, location)"
                + " VALUES (?, ST_SetSRID(ST_MakePoint(0, -90), 4326)::geography)", id);
        return id;
    }
}
