package com.scaler.ecom.user.controller;

import com.scaler.ecom.user.config.SecurityConfig;
import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.dto.AuthResponse;
import com.scaler.ecom.user.dto.LoginRequest;
import com.scaler.ecom.user.dto.RegisterRequest;
import com.scaler.ecom.user.dto.UserResponse;
import com.scaler.ecom.user.exception.EmailAlreadyRegisteredException;
import com.scaler.ecom.user.exception.InvalidCredentialsException;
import com.scaler.ecom.user.security.AuthenticatedUser;
import com.scaler.ecom.user.security.JwtService;
import com.scaler.ecom.user.dto.AddressResponse;
import com.scaler.ecom.user.exception.InvalidResetTokenException;
import com.scaler.ecom.user.service.AddressService;
import com.scaler.ecom.user.service.AuthService;
import com.scaler.ecom.user.service.PasswordResetService;
import com.scaler.ecom.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, UserController.class, AddressController.class})
@Import(SecurityConfig.class)
class AuthAndUserControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean AuthService authService;
    @MockitoBean UserService userService;
    @MockitoBean JwtService jwtService;
    @MockitoBean PasswordResetService passwordResetService;
    @MockitoBean AddressService addressService;

    private static final UserResponse ALICE =
            new UserResponse(1L, "alice@example.com", "Alice", null, Role.CUSTOMER, LocalDateTime.of(2026, 10, 15, 10, 0));

    @Test
    void registerReturns201() throws Exception {
        when(authService.register(any(RegisterRequest.class))).thenReturn(ALICE);

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"Secret123","fullName":"Alice"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void registerValidatesInput() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email","password":"short","fullName":""}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.fullName").exists());
    }

    @Test
    void registerDuplicateEmailReturns409() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new EmailAlreadyRegisteredException("alice@example.com"));

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"Secret123","fullName":"Alice"}"""))
                .andExpect(status().isConflict());
    }

    @Test
    void loginReturnsToken() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenReturn(new AuthResponse("jwt", "Bearer", 3600));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"Secret123"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void loginWithBadCredentialsReturns401() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenThrow(new InvalidCredentialsException());

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"wrong"}"""))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void meWithInvalidTokenReturns401() throws Exception {
        when(jwtService.parse(anyString())).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer bad"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meWithValidTokenReturnsProfile() throws Exception {
        when(jwtService.parse("good")).thenReturn(Optional.of(new AuthenticatedUser(1L, "alice@example.com", Role.CUSTOMER)));
        when(userService.getById(1L)).thenReturn(ALICE);

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer good"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    private void authenticateAsAlice() {
        when(jwtService.parse("good")).thenReturn(Optional.of(new AuthenticatedUser(1L, "alice@example.com", Role.CUSTOMER)));
    }

    @Test
    void updateProfileValidatesPhone() throws Exception {
        authenticateAsAlice();

        mvc.perform(put("/api/v1/users/me").header("Authorization", "Bearer good")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Alice","phone":"abc"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.phone").exists());
    }

    @Test
    void changePasswordReturns204() throws Exception {
        authenticateAsAlice();

        mvc.perform(put("/api/v1/users/me/password").header("Authorization", "Bearer good")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Secret123","newPassword":"NewSecret1"}"""))
                .andExpect(status().isNoContent());
    }

    @Test
    void createAddressReturns201() throws Exception {
        authenticateAsAlice();
        when(addressService.create(eq(1L), any())).thenReturn(new AddressResponse(5L, "Home", "Alice",
                "9876543210", "1 Main St", null, "Kakinada", "AP", "533001", "India", true));

        mvc.perform(post("/api/v1/users/me/addresses").header("Authorization", "Bearer good")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"label":"Home","recipientName":"Alice","phone":"9876543210","line1":"1 Main St",
                                 "city":"Kakinada","state":"AP","postalCode":"533001","country":"India"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.defaultAddress").value(true));
    }

    @Test
    void addressesRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/users/me/addresses")).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetRequestIsPublicAndAlways202() throws Exception {
        mvc.perform(post("/api/v1/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"anyone@example.com"}"""))
                .andExpect(status().isAccepted());
        verify(passwordResetService).request("anyone@example.com");
    }

    @Test
    void passwordResetConfirmWithBadTokenReturns400() throws Exception {
        doThrow(new InvalidResetTokenException()).when(passwordResetService).confirm(anyString(), anyString());

        mvc.perform(post("/api/v1/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"bad","newPassword":"NewSecret1"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Password reset failed"));
    }
}
