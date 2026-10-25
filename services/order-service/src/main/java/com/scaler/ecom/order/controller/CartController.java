package com.scaler.ecom.order.controller;

import com.scaler.ecom.order.dto.CartItemRequest;
import com.scaler.ecom.order.dto.CartResponse;
import com.scaler.ecom.order.security.AuthenticatedUser;
import com.scaler.ecom.order.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "Cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(summary = "My cart, priced live from the catalog")
    public CartResponse get(@AuthenticationPrincipal AuthenticatedUser user) {
        return cartService.view(user.id());
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Add a product or set its quantity (1-10)")
    public CartResponse setItem(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long productId,
                                @Valid @RequestBody CartItemRequest request) {
        return cartService.setItem(user.id(), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove a product from the cart")
    public CartResponse removeItem(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long productId) {
        return cartService.removeItem(user.id(), productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Empty the cart")
    public void clear(@AuthenticationPrincipal AuthenticatedUser user) {
        cartService.clear(user.id());
    }
}
