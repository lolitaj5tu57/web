package com.quitters.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.quitters.bio.BioRepository;
import com.quitters.profile.ProfileRepository;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// @Transactional: every test is rolled back, so no test users stay in the database
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository users;

    @Autowired
    ProfileRepository profiles;

    @Autowired
    BioRepository bios;

    @Autowired
    JwtService jwtService;

    ResultActions call(String path, String email, String password) throws Exception {
        String body = "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String tokenOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.token");
    }

    @Test
    void registerReturns201AndWorkingToken() throws Exception {
        ResultActions result = call("/auth/register", "mia@example.com", "password123")
                .andExpect(status().isCreated());

        UserEntity user = users.findByEmail("mia@example.com").orElseThrow();
        assertThat(jwtService.parseUserId(tokenOf(result))).contains(user.getId());
        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain("password123");
        assertThat(profiles.findById(user.getId())).isPresent();
        assertThat(bios.findById(user.getId())).isPresent();
    }

    @Test
    void emailIsStoredLowercaseAndTrimmed() throws Exception {
        call("/auth/register", "  Mia@Example.COM ", "password123").andExpect(status().isCreated());

        assertThat(users.findByEmail("mia@example.com")).isPresent();
        call("/auth/login", "MIA@example.com", "password123").andExpect(status().isOk());
    }

    @Test
    void duplicateEmailGives409() throws Exception {
        call("/auth/register", "mia@example.com", "password123").andExpect(status().isCreated());

        call("/auth/register", "MIA@example.com", "other-password")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));
    }

    @Test
    void invalidInputGives400() throws Exception {
        call("/auth/register", "not-an-email", "password123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
        call("/auth/register", "mia@example.com", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void passwordOver72BytesGives400() throws Exception {
        // 40 characters, but 80 bytes: bcrypt would silently ignore the end
        call("/auth/register", "mia@example.com", "ä".repeat(40))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PASSWORD_TOO_LONG"));
    }

    @Test
    void loginReturnsTokenForCorrectPassword() throws Exception {
        call("/auth/register", "mia@example.com", "password123");
        Long id = users.findByEmail("mia@example.com").orElseThrow().getId();

        ResultActions result = call("/auth/login", "mia@example.com", "password123")
                .andExpect(status().isOk());
        assertThat(jwtService.parseUserId(tokenOf(result))).contains(id);
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveSame401() throws Exception {
        call("/auth/register", "mia@example.com", "password123");

        String wrongPassword = call("/auth/login", "mia@example.com", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = call("/auth/login", "nobody@example.com", "password123")
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).isEqualTo(unknownEmail);
    }
}
