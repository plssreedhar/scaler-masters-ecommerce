package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;
import com.scaler.ecom.user.domain.UserStatus;
import com.scaler.ecom.user.dto.AuthResponse;
import com.scaler.ecom.user.dto.LoginRequest;
import com.scaler.ecom.user.dto.RegisterRequest;
import com.scaler.ecom.user.dto.UserResponse;
import com.scaler.ecom.user.event.UserRegisteredEvent;
import com.scaler.ecom.user.exception.EmailAlreadyRegisteredException;
import com.scaler.ecom.user.exception.InvalidCredentialsException;
import com.scaler.ecom.user.repository.UserRepository;
import com.scaler.ecom.user.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock ApplicationEventPublisher events;

    AuthService authService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-15T10:00:00Z"), ZoneOffset.UTC);
        authService = new AuthService(userRepository, passwordEncoder, jwtService, events, clock);
    }

    private static User savedUser(String email, String hash) {
        User u = new User(email, hash, "Alice", Role.CUSTOMER);
        ReflectionTestUtils.setField(u, "id", 1L);
        return u;
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndPublishesEvent() {
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123")).thenReturn("bcrypt-hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 1L);
            return u;
        });

        UserResponse response = authService.register(new RegisterRequest("  Alice@Example.com ", "Secret123", " Alice "));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("alice@example.com");
        assertThat(response.fullName()).isEqualTo("Alice");
        assertThat(response.role()).isEqualTo(Role.CUSTOMER);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");

        ArgumentCaptor<UserRegisteredEvent> event = ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().userId()).isEqualTo(1L);
        assertThat(event.getValue().email()).isEqualTo("alice@example.com");
        assertThat(event.getValue().eventId()).isNotBlank();
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice@example.com", "Secret123", "Alice")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(userRepository, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void registerTranslatesUniqueConstraintRaceToConflict() {
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("hash");
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice@example.com", "Secret123", "Alice")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(events, never()).publishEvent(any());
    }

    @Test
    void loginReturnsBearerTokenForValidCredentials() {
        User user = savedUser("alice@example.com", "hash");
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(jwtService.issueAccessToken(user)).thenReturn("jwt");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(3600L);

        AuthResponse response = authService.login(new LoginRequest("ALICE@example.com", "Secret123"));

        assertThat(response).isEqualTo(new AuthResponse("jwt", "Bearer", 3600L));
    }

    @Test
    void loginFailsForWrongPassword() {
        when(userRepository.findByEmailIgnoreCase("alice@example.com"))
                .thenReturn(Optional.of(savedUser("alice@example.com", "hash")));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginFailsForUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "Secret123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginFailsForDisabledUser() {
        User user = savedUser("alice@example.com", "hash");
        ReflectionTestUtils.setField(user, "status", UserStatus.DISABLED);
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", "Secret123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
