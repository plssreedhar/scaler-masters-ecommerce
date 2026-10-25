package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;
import com.scaler.ecom.user.dto.ChangePasswordRequest;
import com.scaler.ecom.user.dto.UpdateProfileRequest;
import com.scaler.ecom.user.dto.UserResponse;
import com.scaler.ecom.user.exception.CurrentPasswordMismatchException;
import com.scaler.ecom.user.exception.UserNotFoundException;
import com.scaler.ecom.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks UserService userService;

    private static User alice() {
        User u = new User("alice@example.com", "old-hash", "Alice", Role.CUSTOMER);
        ReflectionTestUtils.setField(u, "id", 1L);
        return u;
    }

    @Test
    void updateProfileTrimsAndBlankPhoneBecomesNull() {
        User user = alice();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse r = userService.updateProfile(1L, new UpdateProfileRequest("  Alice B ", " "));

        assertThat(r.fullName()).isEqualTo("Alice B");
        assertThat(r.phone()).isNull();
    }

    @Test
    void updateProfileOfMissingUserThrows() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateProfile(9L, new UpdateProfileRequest("X", null)))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void changePasswordRequiresCorrectCurrentPassword() {
        User user = alice();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(1L, new ChangePasswordRequest("wrong", "NewSecret1")))
                .isInstanceOf(CurrentPasswordMismatchException.class);
        assertThat(user.getPasswordHash()).isEqualTo("old-hash");
    }

    @Test
    void changePasswordStoresNewHash() {
        User user = alice();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("NewSecret1")).thenReturn("new-hash");

        userService.changePassword(1L, new ChangePasswordRequest("Secret123", "NewSecret1"));

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
    }
}
