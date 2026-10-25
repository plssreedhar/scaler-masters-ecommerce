package com.scaler.ecom.payment.controller;

import com.scaler.ecom.payment.dto.PaymentResponse;
import com.scaler.ecom.payment.security.AuthenticatedUser;
import com.scaler.ecom.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Payment receipt for one of my orders (ADMIN: any order)")
    public PaymentResponse forOrder(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long orderId) {
        return paymentService.getForOrder(orderId, user);
    }
}
