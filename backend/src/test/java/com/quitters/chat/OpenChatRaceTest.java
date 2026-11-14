package com.quitters.chat;

import static org.assertj.core.api.Assertions.assertThat;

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

// Both users press "Chat" at the same moment: they must get the same, single chat.
// Not @Transactional: the two calls run on their own threads and really commit,
// so the test users are deleted after each run instead.
@SpringBootTest
class OpenChatRaceTest {

    @Autowired
    ChatService chatService;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        // connections and chats are removed by ON DELETE CASCADE
        jdbc.update("DELETE FROM users WHERE email LIKE '%@chat-race.test'");
    }

    @RepeatedTest(10)
    void bothOpenAtOnce() throws Exception {
        long mia = createUser("mia@chat-race.test");
        long tom = createUser("tom@chat-race.test");
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, 'ACCEPTED')", mia, tom);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<Long> miaOpens = pool.submit(() -> {
            start.await();
            return chatService.openChat(mia, tom);
        });
        Future<Long> tomOpens = pool.submit(() -> {
            start.await();
            return chatService.openChat(tom, mia);
        });
        start.countDown(); // release both threads together
        long miaChat = miaOpens.get(10, TimeUnit.SECONDS); // throws if either call failed
        long tomChat = tomOpens.get(10, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(miaChat).isEqualTo(tomChat);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM chats WHERE user_a_id IN (?, ?)",
                Integer.class, mia, tom)).isEqualTo(1);
    }

    long createUser(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash)"
                + " VALUES (?, 'x') RETURNING id", Long.class, email);
    }
}
