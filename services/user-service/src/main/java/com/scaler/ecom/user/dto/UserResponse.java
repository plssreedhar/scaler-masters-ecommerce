package com.scaler.ecom.user.dto;

import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;

import java.time.LocalDateTime;

public record UserResponse(Long id, String email, String fullName, String phone, Role role, LocalDateTime createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getPhone(), user.getRole(), user.getCreatedAt());
    }
}
