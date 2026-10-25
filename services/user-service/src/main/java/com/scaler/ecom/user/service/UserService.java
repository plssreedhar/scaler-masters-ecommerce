package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.User;
import com.scaler.ecom.user.dto.ChangePasswordRequest;
import com.scaler.ecom.user.dto.UpdateProfileRequest;
import com.scaler.ecom.user.dto.UserResponse;
import com.scaler.ecom.user.exception.CurrentPasswordMismatchException;
import com.scaler.ecom.user.exception.UserNotFoundException;
import com.scaler.ecom.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return UserResponse.from(load(id));
    }

    @Transactional
    public UserResponse updateProfile(Long id, UpdateProfileRequest request) {
        User user = load(id);
        String phone = request.phone() == null || request.phone().isBlank() ? null : request.phone().trim();
        user.updateProfile(request.fullName().trim(), phone);
        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    @Transactional
    public void changePassword(Long id, ChangePasswordRequest request) {
        User user = load(id);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new CurrentPasswordMismatchException();
        }
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }
}
