package com.scaler.ecom.user.security;

import com.scaler.ecom.user.config.JwtProperties;
import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long!!";
    private static final Instant NOW = Instant.parse("2026-10-15T10:00:00Z");

    private final JwtProperties props = new JwtProperties(SECRET, "test-issuer", Duration.ofMinutes(15));
    private final JwtService jwtService = new JwtService(props, Clock.fixed(NOW, ZoneOffset.UTC));

    private static User user() {
        User u = new User("alice@example.com", "hash", "Alice", Role.CUSTOMER);
        ReflectionTestUtils.setField(u, "id", 42L);
        return u;
    }

    @Test
    void issuedTokenRoundTripsToPrincipal() {
        String token = jwtService.issueAccessToken(user());

        assertThat(jwtService.parse(token))
                .contains(new AuthenticatedUser(42L, "alice@example.com", Role.CUSTOMER));
        assertThat(jwtService.accessTokenTtlSeconds()).isEqualTo(900);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = jwtService.issueAccessToken(user());
        JwtService later = new JwtService(props, Clock.fixed(NOW.plus(Duration.ofMinutes(16)), ZoneOffset.UTC));

        assertThat(later.parse(token)).isEmpty();
    }

    @Test
    void tokenSignedWithDifferentKeyIsRejected() {
        JwtService other = new JwtService(
                new JwtProperties("another-secret-key-that-is-32-bytes-or-more!!", "test-issuer", Duration.ofMinutes(15)),
                Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(jwtService.parse(other.issueAccessToken(user()))).isEmpty();
    }

    @Test
    void tokenFromDifferentIssuerIsRejected() {
        JwtService other = new JwtService(new JwtProperties(SECRET, "evil-issuer", Duration.ofMinutes(15)),
                Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(jwtService.parse(other.issueAccessToken(user()))).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(jwtService.parse("not-a-jwt")).isEmpty();
        assertThat(jwtService.parse("")).isEmpty();
    }
}
