package com.quitters;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Users for tests that put a recommendation row in by hand. Access and requests check that
 * a stored recommendation still matches (RecommendationCheck), so these users have to:
 * all of them are complete, live in Tallinn and share a struggle (score 65).
 */
public final class TestUsers {

    private TestUsers() {
    }

    /** A complete user named after the email (mia@x.test is "mia"). Returns the id. */
    public static long matching(JdbcTemplate jdbc, String email) {
        long id = jdbc.queryForObject("INSERT INTO users (email, password_hash, name)"
                + " VALUES (?, 'x', ?) RETURNING id", Long.class, email, email.split("@")[0]);
        jdbc.update("INSERT INTO bios (user_id, city_id, struggles, beaten, instead, chronotype,"
                + " check_in_styles, tone) VALUES (?, (SELECT id FROM cities WHERE name = 'Tallinn'),"
                + " '{DOOMSCROLLING}', '{}', '{JIGSAW_PUZZLES}', 'EARLY_BIRD', '{DAILY_TEXTS}',"
                + " 'EITHER_WORKS')", id);
        return id;
    }
}
