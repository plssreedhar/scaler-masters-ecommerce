package com.scaler.ecom.user.security;

import com.scaler.ecom.user.domain.Role;

/** Principal placed in the SecurityContext after a valid JWT is presented. */
public record AuthenticatedUser(Long id, String email, Role role) {
}
