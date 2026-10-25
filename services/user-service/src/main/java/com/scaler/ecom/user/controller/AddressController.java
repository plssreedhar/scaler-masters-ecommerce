package com.scaler.ecom.user.controller;

import com.scaler.ecom.user.dto.AddressRequest;
import com.scaler.ecom.user.dto.AddressResponse;
import com.scaler.ecom.user.security.AuthenticatedUser;
import com.scaler.ecom.user.service.AddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users/me/addresses")
@Tag(name = "Addresses")
@SecurityRequirement(name = "bearerAuth")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @GetMapping
    @Operation(summary = "List my addresses")
    public List<AddressResponse> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return addressService.list(principal.id());
    }

    @GetMapping("/{addressId}")
    @Operation(summary = "Get one of my addresses (used by order-service at checkout)")
    public AddressResponse get(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long addressId) {
        return addressService.get(principal.id(), addressId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an address (first one becomes default)")
    public AddressResponse create(@AuthenticationPrincipal AuthenticatedUser principal,
                                  @Valid @RequestBody AddressRequest request) {
        return addressService.create(principal.id(), request);
    }

    @PutMapping("/{addressId}")
    @Operation(summary = "Update an address")
    public AddressResponse update(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long addressId,
                                  @Valid @RequestBody AddressRequest request) {
        return addressService.update(principal.id(), addressId, request);
    }

    @DeleteMapping("/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an address (default passes to the oldest remaining)")
    public void delete(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long addressId) {
        addressService.delete(principal.id(), addressId);
    }
}
