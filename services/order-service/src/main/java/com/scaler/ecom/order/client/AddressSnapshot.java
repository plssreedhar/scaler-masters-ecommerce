package com.scaler.ecom.order.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The subset of user-service's AddressResponse needed to ship an order. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AddressSnapshot(Long id, String recipientName, String phone, String line1, String line2, String city,
                              String state, String postalCode, String country) {
}
