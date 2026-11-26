package com.quitters.chat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.annotation.DirtiesContext;

// the bonus switched off, so nothing handles /app/typing and nothing is pushed. It is on by
// default (and TYPING_INDICATOR may be set too), so the test switches it off itself.
// DirtiesContext: this app is only used here, so close it (and its database connections) after.
@SpringBootTest(properties = "app.typing-indicator=false")
@DirtiesContext
class TypingDisabledTest {

    @Autowired
    ApplicationContext context;

    @Test
    void typingHandlerIsNotCreated() {
        assertThat(context.getBeanNamesForType(TypingController.class)).isEmpty();
    }
}
