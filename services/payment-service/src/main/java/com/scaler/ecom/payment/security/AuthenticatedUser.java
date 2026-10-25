package com.scaler.ecom.payment.security;

public record AuthenticatedUser(Long id, String email, String role) {
}
