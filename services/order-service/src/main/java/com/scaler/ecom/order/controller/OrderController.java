package com.scaler.ecom.order.controller;

import com.scaler.ecom.order.dto.CancelRequest;
import com.scaler.ecom.order.dto.CheckoutRequest;
import com.scaler.ecom.order.dto.OrderResponse;
import com.scaler.ecom.order.dto.OrderSummary;
import com.scaler.ecom.order.dto.PageResponse;
import com.scaler.ecom.order.dto.StatusUpdateRequest;
import com.scaler.ecom.order.security.AuthenticatedUser;
import com.scaler.ecom.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Checkout the cart. Send an Idempotency-Key header to make retries safe.")
    public ResponseEntity<OrderResponse> checkout(@AuthenticationPrincipal AuthenticatedUser user,
                                                  @Valid @RequestBody CheckoutRequest request,
                                                  @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                  @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        OrderService.CheckoutResult result = orderService.checkout(user.id(), request, key, authorization);
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .header("Idempotent-Replayed", String.valueOf(result.replayed()))
                .body(result.order());
    }

    @GetMapping
    @Operation(summary = "My order history, newest first")
    public PageResponse<OrderSummary> list(@AuthenticationPrincipal AuthenticatedUser user,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return orderService.listMine(user.id(), page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Order detail with tracking history")
    public OrderResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return orderService.get(id, user);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an order that hasn't shipped")
    public OrderResponse cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                                @Valid @RequestBody(required = false) CancelRequest request) {
        return orderService.cancel(id, user, request == null ? null : request.reason());
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "ADMIN: mark an order SHIPPED or DELIVERED")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return orderService.updateFulfilmentStatus(id, request.status(), request.reason());
    }
}
