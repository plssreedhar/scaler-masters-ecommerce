package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;
import com.scaler.ecom.user.dto.AuthResponse;
import com.scaler.ecom.user.dto.LoginRequest;
import com.scaler.ecom.user.dto.RegisterRequest;
import com.scaler.ecom.user.dto.UserResponse;
import com.scaler.ecom.user.event.UserRegisteredEvent;
import com.scaler.ecom.user.exception.EmailAlreadyRegisteredException;
import com.scaler.ecom.user.exception.InvalidCredentialsException;
import com.scaler.ecom.user.repository.UserRepository;
import com.scaler.ecom.user.security.JwtService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       ApplicationEventPublisher events, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName().trim(), Role.CUSTOMER);
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two concurrent registrations raced past the exists-check; the unique index decides.
            throw new EmailAlreadyRegisteredException(email);
        }
        events.publishEvent(UserRegisteredEvent.of(user.getId(), user.getEmail(), user.getFullName(), clock.instant()));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalize(request.email()))
                .filter(User::isActive)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return AuthResponse.bearer(jwtService.issueAccessToken(user), jwtService.accessTokenTtlSeconds());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
