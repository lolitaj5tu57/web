package com.quitters.chat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

// default settings: the bonus is off, so nothing handles /app/typing and nothing is pushed
@SpringBootTest
class TypingDisabledTest {

    @Autowired
    ApplicationContext context;

    @Test
    void typingHandlerIsNotCreated() {
        assertThat(context.getBeanNamesForType(TypingController.class)).isEmpty();
    }
}
