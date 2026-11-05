package com.quitters.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import com.quitters.config.AppProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

// plain unit test: no Spring, no database
class JwtServiceTest {

    static final String SECRET = "test-secret-that-is-at-least-32-bytes-long";

    final JwtService jwt = new JwtService(props(SECRET));

    static AppProperties props(String secret) {
        return new AppProperties(new AppProperties.Jwt(secret, 60), "./uploads", "http://localhost:5173");
    }

    @Test
    void tokenRoundTrip() {
        String token = jwt.createToken(42);
        assertThat(jwt.parseUserId(token)).contains(42L);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwt.createToken(42);
        // change one character in the middle of the signature (the last part)
        int i = token.lastIndexOf('.') + 10;
        char c = token.charAt(i);
        String tampered = token.substring(0, i) + (c == 'A' ? 'B' : 'A') + token.substring(i + 1);
        assertThat(jwt.parseUserId(tampered)).isEmpty();
    }

    @Test
    void tokenSignedWithOtherSecretIsRejected() {
        JwtService other = new JwtService(props("another-secret-that-is-also-32-bytes-long"));
        assertThat(jwt.parseUserId(other.createToken(42))).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        Instant past = Instant.now().minusSeconds(3600);
        String expired = Jwts.builder()
                .subject("42")
                .issuedAt(Date.from(past.minusSeconds(60)))
                .expiration(Date.from(past))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
        assertThat(jwt.parseUserId(expired)).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(jwt.parseUserId("not-a-token")).isEmpty();
        assertThat(jwt.parseUserId("")).isEmpty();
    }
}