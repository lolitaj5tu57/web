package com.quitters.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quitters.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityConfigTest.WhoAmIController.class)
class SecurityConfigTest {

    // test-only endpoint that returns the logged-in user id
    @RestController
    static class WhoAmIController {
        @GetMapping("/test/whoami")
        Long whoami(@AuthenticationPrincipal Long userId) {
            return userId;
        }
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void noTokenGives401Json() throws Exception {
        mockMvc.perform(get("/test/whoami"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void badTokenGives401() throws Exception {
        mockMvc.perform(get("/test/whoami").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validTokenSetsUserId() throws Exception {
        String token = jwtService.createToken(42);
        mockMvc.perform(get("/test/whoami").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("42"));
    }

    @Test
    void authRoutesArePublic() throws Exception {
        // no controller there yet, but it must reach the app (404), not be blocked (401)
        mockMvc.perform(get("/auth/nothing-here"))
                .andExpect(status().isNotFound());
    }

    @Test
    void passwordsAreHashedWithBcrypt() {
        String hash = passwordEncoder.encode("secret-password");
        assertThat(hash).startsWith("$2").isNotEqualTo("secret-password");
        assertThat(passwordEncoder.matches("secret-password", hash)).isTrue();
        assertThat(passwordEncoder.matches("wrong-password", hash)).isFalse();
    }
}
