package com.scaler.ecom.order.controller;

import com.scaler.ecom.order.config.SecurityConfig;
import com.scaler.ecom.order.domain.OrderStatus;
import com.scaler.ecom.order.domain.PaymentMethod;
import com.scaler.ecom.order.dto.OrderResponse;
import com.scaler.ecom.order.exception.CheckoutConflictException;
import com.scaler.ecom.order.security.AuthenticatedUser;
import com.scaler.ecom.order.security.JwtVerifier;
import com.scaler.ecom.order.service.CartService;
import com.scaler.ecom.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {OrderController.class, CartController.class})
@Import(SecurityConfig.class)
class OrderControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean OrderService orderService;
    @MockitoBean CartService cartService;
    @MockitoBean JwtVerifier jwtVerifier;

    private static final OrderResponse ORDER = new OrderResponse(100L, 1L, OrderStatus.PENDING_PAYMENT,
            new BigDecimal("999.00"), "INR", PaymentMethod.UPI, null,
            new OrderResponse.Address("Alice", "9876543210", "1 Main St", null, "Kakinada", "AP", "533001", "India"),
            List.of(), List.of(), null, null);

    private static final String CHECKOUT = """
            {"addressId":7,"paymentMethod":"UPI"}""";

    @BeforeEach
    void tokens() {
        when(jwtVerifier.verify(anyString())).thenReturn(Optional.empty());
        when(jwtVerifier.verify("alice")).thenReturn(Optional.of(new AuthenticatedUser(1L, "a@x.io", "CUSTOMER")));
        when(jwtVerifier.verify("admin")).thenReturn(Optional.of(new AuthenticatedUser(9L, "ad@x.io", "ADMIN")));
    }

    @Test
    void ordersRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    void checkoutReturns201AndForwardsTokenAndKey() throws Exception {
        when(orderService.checkout(eq(1L), any(), eq("k1"), eq("Bearer alice")))
                .thenReturn(new OrderService.CheckoutResult(ORDER, false));

        mvc.perform(post("/api/v1/orders").header("Authorization", "Bearer alice").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(CHECKOUT))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "false"))
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void replayedCheckoutReturns200() throws Exception {
        when(orderService.checkout(eq(1L), any(), eq("k1"), anyString()))
                .thenReturn(new OrderService.CheckoutResult(ORDER, true));

        mvc.perform(post("/api/v1/orders").header("Authorization", "Bearer alice").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(CHECKOUT))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"));
    }

    @Test
    void checkoutConflictListsProblems() throws Exception {
        when(orderService.checkout(eq(1L), any(), any(), anyString()))
                .thenThrow(new CheckoutConflictException(List.of("Lamp: only 1 in stock, 2 requested")));

        mvc.perform(post("/api/v1/orders").header("Authorization", "Bearer alice")
                        .contentType(MediaType.APPLICATION_JSON).content(CHECKOUT))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.problems[0]").value("Lamp: only 1 in stock, 2 requested"));
    }

    @Test
    void checkoutValidatesBody() throws Exception {
        mvc.perform(post("/api/v1/orders").header("Authorization", "Bearer alice")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.addressId").exists())
                .andExpect(jsonPath("$.errors.paymentMethod").exists());
    }

    @Test
    void customerCannotChangeFulfilmentStatus() throws Exception {
        mvc.perform(patch("/api/v1/orders/100/status").header("Authorization", "Bearer alice")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"SHIPPED"}"""))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanChangeFulfilmentStatus() throws Exception {
        when(orderService.updateFulfilmentStatus(100L, OrderStatus.SHIPPED, null)).thenReturn(ORDER);

        mvc.perform(patch("/api/v1/orders/100/status").header("Authorization", "Bearer admin")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"SHIPPED"}"""))
                .andExpect(status().isOk());
    }

    @Test
    void cartQuantityMustBePositive() throws Exception {
        mvc.perform(put("/api/v1/cart/items/10").header("Authorization", "Bearer alice")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"quantity":0}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelWithoutBodyIsAllowed() throws Exception {
        when(orderService.cancel(eq(100L), any(), isNull())).thenReturn(ORDER);

        mvc.perform(post("/api/v1/orders/100/cancel").header("Authorization", "Bearer alice"))
                .andExpect(status().isOk());
    }
}
