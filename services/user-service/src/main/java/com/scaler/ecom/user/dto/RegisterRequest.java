package com.scaler.ecom.user.dto;

import com.scaler.ecom.user.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @StrongPassword String password,
        @NotBlank @Size(max = 120) String fullName
) {
}
