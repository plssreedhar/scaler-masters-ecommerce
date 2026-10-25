package com.scaler.ecom.user.dto;

import com.scaler.ecom.user.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(@NotBlank String currentPassword, @StrongPassword String newPassword) {
}
