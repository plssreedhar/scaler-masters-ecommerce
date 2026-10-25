package com.scaler.ecom.product.security;

public record AuthenticatedUser(Long id, String email, String role) {
}
