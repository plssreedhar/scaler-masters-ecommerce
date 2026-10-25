package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.PasswordResetToken;
import com.scaler.ecom.user.domain.User;
import com.scaler.ecom.user.event.PasswordResetRequestedEvent;
import com.scaler.ecom.user.exception.InvalidResetTokenException;
import com.scaler.ecom.user.repository.PasswordResetTokenRepository;
import com.scaler.ecom.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Forgot-password flow:
 *  1. request(email): always succeeds from the caller's view (no account enumeration). For an active user,
 *     invalidates older tokens, stores SHA-256(token) with a TTL and publishes the raw token in an event.
 *  2. confirm(token, newPassword): token must exist, be unused and unexpired; it is single-use.
 */
@Service
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Duration tokenTtl;

    public PasswordResetService(UserRepository userRepository, PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder, ApplicationEventPublisher events, Clock clock,
                                @Value("${app.password-reset.token-ttl:PT15M}") Duration tokenTtl) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
        this.clock = clock;
        this.tokenTtl = tokenTtl;
    }

    @Transactional
    public void request(String email) {
        userRepository.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT))
                .filter(User::isActive)
                .ifPresent(this::issueToken);
    }

    @Transactional
    public void confirm(String rawToken, String newPassword) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
        PasswordResetToken token = tokenRepository.findByTokenHash(sha256(rawToken))
                .filter(t -> t.isUsable(now))
                .orElseThrow(InvalidResetTokenException::new);
        User user = userRepository.findById(token.getUserId())
                .filter(User::isActive)
                .orElseThrow(InvalidResetTokenException::new);
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        token.markUsed(now);
    }

    private void issueToken(User user) {
        Instant now = clock.instant();
        LocalDateTime nowUtc = LocalDateTime.ofInstant(now, ZoneOffset.UTC);
        tokenRepository.findByUserIdAndUsedAtIsNull(user.getId()).forEach(t -> t.markUsed(nowUtc));

        String rawToken = newRawToken();
        Instant expiresAt = now.plus(tokenTtl);
        tokenRepository.save(new PasswordResetToken(user.getId(), sha256(rawToken), nowUtc,
                LocalDateTime.ofInstant(expiresAt, ZoneOffset.UTC)));
        events.publishEvent(PasswordResetRequestedEvent.of(user.getId(), user.getEmail(), user.getFullName(),
                rawToken, expiresAt, now));
    }

    static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
