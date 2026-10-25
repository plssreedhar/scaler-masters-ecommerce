package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.PasswordResetToken;
import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;
import com.scaler.ecom.user.event.PasswordResetRequestedEvent;
import com.scaler.ecom.user.exception.InvalidResetTokenException;
import com.scaler.ecom.user.repository.PasswordResetTokenRepository;
import com.scaler.ecom.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-25T10:00:00Z");
    private static final LocalDateTime NOW_UTC = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);

    @Mock UserRepository userRepository;
    @Mock PasswordResetTokenRepository tokenRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock ApplicationEventPublisher events;

    PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(userRepository, tokenRepository, passwordEncoder, events,
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofMinutes(15));
    }

    private static User alice() {
        User u = new User("alice@example.com", "old-hash", "Alice", Role.CUSTOMER);
        ReflectionTestUtils.setField(u, "id", 1L);
        return u;
    }

    @Test
    void requestForUnknownEmailDoesNothingAndDoesNotFail() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        service.request("Ghost@Example.com ");

        verify(tokenRepository, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void requestStoresOnlyHashAndPublishesRawTokenAndInvalidatesOldTokens() {
        PasswordResetToken old = new PasswordResetToken(1L, "old", NOW_UTC.minusMinutes(5), NOW_UTC.plusMinutes(10));
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(alice()));
        when(tokenRepository.findByUserIdAndUsedAtIsNull(1L)).thenReturn(List.of(old));

        service.request("alice@example.com");

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(saved.capture());
        ArgumentCaptor<PasswordResetRequestedEvent> event = ArgumentCaptor.forClass(PasswordResetRequestedEvent.class);
        verify(events).publishEvent(event.capture());

        String raw = event.getValue().resetToken();
        assertThat(raw).hasSizeGreaterThanOrEqualTo(43);
        assertThat(saved.getValue().getTokenHash()).isEqualTo(PasswordResetService.sha256(raw)).isNotEqualTo(raw);
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW_UTC.plusMinutes(15));
        assertThat(old.getUsedAt()).isEqualTo(NOW_UTC);
    }

    @Test
    void confirmWithValidTokenChangesPasswordAndConsumesToken() {
        User user = alice();
        PasswordResetToken token = new PasswordResetToken(1L, PasswordResetService.sha256("raw"),
                NOW_UTC.minusMinutes(1), NOW_UTC.plusMinutes(14));
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256("raw"))).thenReturn(Optional.of(token));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("NewSecret1")).thenReturn("new-hash");

        service.confirm("raw", "NewSecret1");

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        assertThat(token.getUsedAt()).isEqualTo(NOW_UTC);
    }

    @Test
    void confirmWithExpiredTokenFails() {
        PasswordResetToken token = new PasswordResetToken(1L, PasswordResetService.sha256("raw"),
                NOW_UTC.minusMinutes(20), NOW_UTC.minusMinutes(5));
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.confirm("raw", "NewSecret1")).isInstanceOf(InvalidResetTokenException.class);
    }

    @Test
    void confirmWithUsedTokenFails() {
        PasswordResetToken token = new PasswordResetToken(1L, PasswordResetService.sha256("raw"),
                NOW_UTC.minusMinutes(1), NOW_UTC.plusMinutes(14));
        token.markUsed(NOW_UTC.minusSeconds(30));
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.confirm("raw", "NewSecret1")).isInstanceOf(InvalidResetTokenException.class);
    }

    @Test
    void confirmWithUnknownTokenFails() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirm("nope", "NewSecret1")).isInstanceOf(InvalidResetTokenException.class);
    }
}
