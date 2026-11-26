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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

// the bonus switched off, so the app behaves as if it was never added. Set here, not left to
// the default, so the test also passes when ONLINE_STATUS=true is set in the environment.
// DirtiesContext: this app is only used here, so close it (and its database connections) after.
@SpringBootTest(properties = "app.online-status=false")
@AutoConfigureMockMvc
@DirtiesContext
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
