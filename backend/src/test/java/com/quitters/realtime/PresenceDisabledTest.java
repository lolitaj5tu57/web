package com.quitters.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quitters.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

// default settings: the bonus is off, so the app behaves as if it was never added
@SpringBootTest
@AutoConfigureMockMvc
class PresenceDisabledTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    ApplicationContext context;

    @Test
    void trackerIsNotCreated() {
        assertThat(context.getBeanNamesForType(PresenceTracker.class)).isEmpty();
    }

    @Test
    void presenceRouteDoesNotExist() throws Exception {
        mockMvc.perform(get("/users/1/presence")
                        .header("Authorization", "Bearer " + jwtService.createToken(1)))
                .andExpect(status().isNotFound());
    }
}
