package com.scaler.ecom.payment.controller;

import com.scaler.ecom.payment.config.SecurityConfig;
import com.scaler.ecom.payment.domain.PaymentStatus;
import com.scaler.ecom.payment.dto.PaymentResponse;
import com.scaler.ecom.payment.exception.PaymentNotFoundException;
import com.scaler.ecom.payment.security.AuthenticatedUser;
import com.scaler.ecom.payment.security.JwtVerifier;
import com.scaler.ecom.payment.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@Import(SecurityConfig.class)
class PaymentControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean PaymentService paymentService;
    @MockitoBean JwtVerifier jwtVerifier;

    @BeforeEach
    void tokens() {
        when(jwtVerifier.verify(anyString())).thenReturn(Optional.empty());
        when(jwtVerifier.verify("alice")).thenReturn(Optional.of(new AuthenticatedUser(1L, "a@x.io", "CUSTOMER")));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/payments/orders/100")).andExpect(status().isUnauthorized());
    }

    @Test
    void returnsReceipt() throws Exception {
        when(paymentService.getForOrder(eq(100L), any())).thenReturn(new PaymentResponse("pay_x", 100L,
                new BigDecimal("999.00"), "INR", "UPI", PaymentStatus.COMPLETED, null, "MOCK", "mock_txn_1", null,
                List.of()));

        mvc.perform(get("/api/v1/payments/orders/100").header("Authorization", "Bearer alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentId").value("pay_x"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void unknownOrForeignPaymentIs404() throws Exception {
        when(paymentService.getForOrder(eq(5L), any())).thenThrow(new PaymentNotFoundException(5L));

        mvc.perform(get("/api/v1/payments/orders/5").header("Authorization", "Bearer alice"))
                .andExpect(status().isNotFound());
    }
}
