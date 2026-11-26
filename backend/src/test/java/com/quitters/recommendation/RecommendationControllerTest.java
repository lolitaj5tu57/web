package com.quitters.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quitters.auth.JwtService;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

// The showcase users from docs/decisions.md section 5.5, through the real endpoint.
// @Transactional: every test is rolled back, so no test rows stay in the database.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecommendationControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    long mia;
    long jonas;
    long sara;
    long lena;
    long tom;
    long erik;

    @BeforeEach
    void createShowcaseUsers() {
        // Exclude existing profiles from the candidate pool until the test rolls back.
        jdbc.update("UPDATE bios SET tone = NULL WHERE tone IS NOT NULL");
        mia = user("mia", "Tallinn", "DOOMSCROLLING,COUCH_POTATOING", "", "JIGSAW_PUZZLES,ICE_SWIMMING",
                "EARLY_BIRD", "DAILY_TEXTS", "GENTLE_CHEERLEADER");
        jonas = user("jonas", "Tallinn", "PROCRASTINATION", "DOOMSCROLLING,COUCH_POTATOING",
                "JIGSAW_PUZZLES,LEGO_BUILDING", "EARLY_BIRD", "DAILY_TEXTS,WEEKLY_CALL",
                "STRICT_DRILL_SERGEANT");
        sara = user("sara", "Tallinn", "DOOMSCROLLING,SUGAR_SNACKING", "",
                "JIGSAW_PUZZLES,ICE_SWIMMING,KNITTING", "FLEXIBLE", "DAILY_TEXTS", "GENTLE_CHEERLEADER");
        lena = user("lena", "Tallinn", "COUCH_POTATOING,PROCRASTINATION,COFFEE_OVERLOAD", "", "GYM",
                "NIGHT_OWL", "WEEKLY_CALL", "STRICT_DRILL_SERGEANT");
        tom = user("tom", "Tallinn", "GAMING_MARATHONS", "FRIDGE_STARING", "GYM",
                "NIGHT_OWL", "WEEKLY_CALL", "STRICT_DRILL_SERGEANT");
        // same bio as Jonas, but in Tartu
        erik = user("erik", "Tartu", "PROCRASTINATION", "DOOMSCROLLING,COUCH_POTATOING",
                "JIGSAW_PUZZLES,LEGO_BUILDING", "EARLY_BIRD", "DAILY_TEXTS,WEEKLY_CALL",
                "STRICT_DRILL_SERGEANT");
    }

    @Test
    void needsLogin() throws Exception {
        mockMvc.perform(get("/recommendations")).andExpect(status().isUnauthorized());
    }

    @Test
    void miaGetsJonasThenSara() throws Exception {
        // Jonas 58.5 (mentor), Sara 52.5 (peer); Lena is too weak (12.5), Tom has no link,
        // Erik lives in Tartu
        assertRecommendations(mia, jonas, sara);
        assertThat(storedFor(mia)).containsExactly(jonas + ":58.5", sara + ":52.5");
    }

    @Test
    void gpsAllowsNearbyUsersFromDifferentCities() throws Exception {
        location(erik, 0, 25);
        assertRecommendations(mia, jonas, erik, sara);
        as(mia, get("/users/" + erik)).andExpect(status().isOk());
        as(mia, get("/users/" + erik + "/bio")).andExpect(status().isOk());
        as(mia, post("/connection-requests/" + erik)).andExpect(status().isNoContent());
    }

    @Test
    void sameCityDoesNotOverrideDistantGps() throws Exception {
        location(jonas, 30000, 25);
        assertRecommendations(mia, sara);
    }

    @Test
    void smallerRadiusWinsInBothDirections() throws Exception {
        location(mia, 0, 10);
        location(jonas, 8000, 5);
        assertRecommendations(mia, sara);
        as(jonas, get("/recommendations"))
                .andExpect(jsonPath("$[?(@.id == " + mia + ")]").isEmpty());

        jdbc.update("UPDATE user_locations SET max_radius_km = 10 WHERE user_id = ?", jonas);
        assertRecommendations(mia, jonas, sara);
        as(jonas, get("/recommendations"))
                .andExpect(jsonPath("$[?(@.id == " + mia + ")]").isNotEmpty());
    }

    @Test
    void radiusIsMeasuredInKilometres() throws Exception {
        location(mia, 0, 10);
        location(jonas, 9999, 200);
        assertRecommendations(mia, jonas, sara);
        jdbc.update("DELETE FROM user_locations WHERE user_id = ?", jonas);
        location(jonas, 10001, 200);
        assertRecommendations(mia, sara);
    }

    @Test
    void missingLocationRowDefaultsTo25Km() throws Exception {
        location(jonas, 26000, 200);
        assertRecommendations(mia, sara);
        // A saved radius without GPS must still use Mia's city centre.
        jdbc.update("INSERT INTO user_locations (user_id, max_radius_km) VALUES (?, 30)", mia);
        assertRecommendations(mia, jonas, sara);
    }

    @Test
    void nullGpsFallsBackToCityAndRadiusChangesApplyOnRefresh() throws Exception {
        location(jonas, 26000, 30);
        jdbc.update("INSERT INTO user_locations (user_id) VALUES (?)", mia);
        assertRecommendations(mia, sara);
        jdbc.update("UPDATE user_locations SET max_radius_km = 30 WHERE user_id = ?", mia);
        assertRecommendations(mia, jonas, sara);
        jdbc.update("UPDATE user_locations SET location = NULL WHERE user_id = ?", jonas);
        assertRecommendations(mia, jonas, sara);
    }

    void location(long userId, double metresNorthOfTallinn, int radius) {
        jdbc.update("""
                INSERT INTO user_locations (user_id, location, max_radius_km)
                SELECT ?, ST_Project(location, ?, 0), ? FROM cities WHERE name = 'Tallinn'
                """, userId, metresNorthOfTallinn, radius);
    }

    @Test
    void theStoredListOpensProfilesAndConnecting() throws Exception {
        as(mia, get("/users/" + jonas + "/bio")).andExpect(status().isNotFound());
        assertRecommendations(mia, jonas, sara);

        // AccessService and connection requests read the stored list
        as(mia, get("/users/" + jonas + "/bio")).andExpect(status().isOk());
        as(mia, post("/connection-requests/" + jonas)).andExpect(status().isNoContent());

        // a pending request moves Jonas to Requests, so he leaves the list
        assertRecommendations(mia, sara);
        as(mia, get("/users/" + jonas + "/bio")).andExpect(status().isOk()); // still visible
    }

    @Test
    void incompleteProfileGets403() throws Exception {
        jdbc.update("UPDATE bios SET tone = NULL WHERE user_id = ?", mia);
        as(mia, get("/recommendations")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("PROFILE_INCOMPLETE"));
    }

    @Test
    void incompleteCandidatesAreNeverRecommended() throws Exception {
        jdbc.update("UPDATE users SET name = NULL WHERE id = ?", jonas);
        assertRecommendations(mia, sara);
    }

    @Test
    void dismissalsHideBothWays() throws Exception {
        dismissal(jonas, mia); // Jonas dismissed Mia earlier
        assertRecommendations(mia, sara);
        dismissal(mia, sara);
        assertRecommendations(mia);
    }

    @Test
    void requestsAndConnectionsInEitherDirectionAreLeftOut() throws Exception {
        connection(jonas, mia, "PENDING");
        connection(mia, sara, "ACCEPTED");
        assertRecommendations(mia);
    }

    @Test
    void dismissRemovesThemForGoodAndBothWays() throws Exception {
        assertRecommendations(mia, jonas, sara);
        as(mia, post("/recommendations/" + jonas + "/dismiss"))
                .andExpect(status().isNoContent());

        as(mia, get("/users/" + jonas + "/bio")).andExpect(status().isNotFound());
        assertRecommendations(mia, sara);
        // Mia is gone from Jonas's list too (Lena 45.7 and Sara 41.0 are left)
        assertRecommendations(jonas, lena, sara);
    }

    @Test
    void dismissAlsoRemovesTheirWaitingRequest() throws Exception {
        assertRecommendations(mia, jonas, sara);
        connection(jonas, mia, "PENDING"); // Jonas asked while Mia's Discover page was open
        as(mia, post("/recommendations/" + jonas + "/dismiss"))
                .andExpect(status().isNoContent());

        as(mia, get("/connection-requests")).andExpect(content().json("[]", true));
        as(mia, get("/users/" + jonas + "/bio")).andExpect(status().isNotFound());
        as(jonas, get("/users/" + mia + "/bio")).andExpect(status().isNotFound());
    }

    @Test
    void noRequestAfterADismissalEvenFromAStaleList() throws Exception {
        assertRecommendations(mia, jonas, sara);
        dismissal(jonas, mia); // Mia's stored list still has Jonas, but he dismissed her
        as(mia, post("/connection-requests/" + jonas)).andExpect(status().isNotFound());
    }

    @Test
    void dismissingSomeoneNotInMyListIs404() throws Exception {
        assertRecommendations(mia, jonas, sara);
        as(mia, post("/recommendations/" + lena + "/dismiss")).andExpect(status().isNotFound());
        as(mia, post("/recommendations/" + mia + "/dismiss")).andExpect(status().isNotFound());
    }

    @Test
    void atMostTenBestFirstAndTiesByLowerId() throws Exception {
        List<Long> twins = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            // identical to Jonas, so every twin scores 58.5
            twins.add(user("twin" + i, "Tallinn", "PROCRASTINATION",
                    "DOOMSCROLLING,COUCH_POTATOING", "JIGSAW_PUZZLES,LEGO_BUILDING", "EARLY_BIRD",
                    "DAILY_TEXTS,WEEKLY_CALL", "STRICT_DRILL_SERGEANT"));
        }
        List<Long> expected = new ArrayList<>(List.of(jonas));
        expected.addAll(twins.subList(0, 9)); // Jonas has the lowest id of the 58.5 group
        assertRecommendations(mia, expected.stream().mapToLong(Long::longValue).toArray());
    }

    @Test
    void everyRequestReplacesTheStoredList() throws Exception {
        assertRecommendations(mia, jonas, sara);
        jdbc.update("UPDATE bios SET city_id = (SELECT id FROM cities WHERE name = 'Tartu')"
                + " WHERE user_id = ?", sara);
        assertRecommendations(mia, jonas);
        assertThat(storedFor(mia)).containsExactly(jonas + ":58.5");
    }

    @Test
    void movingOutsideMutualRadiusEndsAccessAtOnce() throws Exception {
        assertRecommendations(mia, jonas, sara);
        location(jonas, 30000, 25);
        // Mia has not refreshed, so Jonas is still in her stored list
        assertThat(storedFor(mia)).contains(jonas + ":58.5");
        assertNoAccess(mia, jonas);
    }

    @Test
    void aBioChangeThatBreaksTheMatchEndsAccessAtOnce() throws Exception {
        assertRecommendations(mia, jonas, sara);
        // Jonas no longer lists what he beat: no mentor link and no shared struggle
        jdbc.update("UPDATE bios SET beaten = '{}' WHERE user_id = ?", jonas);
        assertNoAccess(mia, jonas);
    }

    @Test
    void anIncompleteProfileEndsAccessAtOnce() throws Exception {
        assertRecommendations(mia, jonas, sara);
        jdbc.update("UPDATE bios SET tone = NULL WHERE user_id = ?", jonas);
        assertNoAccess(mia, jonas);
    }

    @Test
    void aSmallBioChangeKeepsAccess() throws Exception {
        assertRecommendations(mia, jonas, sara);
        jdbc.update("UPDATE bios SET tone = 'GENTLE_CHEERLEADER' WHERE user_id = ?", jonas);
        as(mia, get("/users/" + jonas + "/bio")).andExpect(status().isOk());
        as(mia, post("/connection-requests/" + jonas)).andExpect(status().isNoContent());
    }

    // ---- helpers ----

    /** Profile, bio and name are 404, and a request is refused (it would open the profile). */
    void assertNoAccess(long viewer, long target) throws Exception {
        as(viewer, get("/users/" + target)).andExpect(status().isNotFound());
        as(viewer, get("/users/" + target + "/profile")).andExpect(status().isNotFound());
        as(viewer, get("/users/" + target + "/bio")).andExpect(status().isNotFound());
        as(viewer, post("/connection-requests/" + target)).andExpect(status().isNotFound());
    }

    void assertRecommendations(long user, long... expectedIds) throws Exception {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < expectedIds.length; i++) {
            json.append(i > 0 ? "," : "").append("{\"id\":").append(expectedIds[i]).append('}');
        }
        as(user, get("/recommendations")).andExpect(status().isOk())
                .andExpect(content().json(json.append(']').toString(), true));
    }

    List<String> storedFor(long user) {
        entityManager.flush(); // the test never commits, so write pending changes before SQL
        return jdbc.queryForList("SELECT recommended_user_id || ':' || score FROM recommendations"
                + " WHERE user_id = ? ORDER BY score DESC, recommended_user_id", String.class, user);
    }

    ResultActions as(long userId, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .header("Authorization", "Bearer " + jwtService.createToken(userId)));
    }

    long user(String name, String city, String struggles, String beaten, String instead,
              String chronotype, String checkIns, String tone) {
        long id = jdbc.queryForObject("INSERT INTO users (email, password_hash, name)"
                + " VALUES (?, 'x', ?) RETURNING id", Long.class, name + "@engine.test", name);
        jdbc.update("INSERT INTO bios (user_id, city_id, struggles, beaten, instead, chronotype,"
                        + " check_in_styles, tone) VALUES (?, (SELECT id FROM cities WHERE name = ?),"
                        + " ?::text[], ?::text[], ?::text[], ?, ?::text[], ?)",
                id, city, array(struggles), array(beaten), array(instead), chronotype,
                array(checkIns), tone);
        return id;
    }

    void dismissal(long user, long dismissed) {
        jdbc.update("INSERT INTO dismissals (user_id, dismissed_user_id) VALUES (?, ?)",
                user, dismissed);
    }

    void connection(long requester, long addressee, String status) {
        jdbc.update("INSERT INTO connections (requester_id, addressee_id, status)"
                + " VALUES (?, ?, ?)", requester, addressee, status);
    }

    static String array(String csv) {
        return "{" + csv + "}";
    }
}
