package com.scaler.ecom.order.security;

public record AuthenticatedUser(Long id, String email, String role) {
}
