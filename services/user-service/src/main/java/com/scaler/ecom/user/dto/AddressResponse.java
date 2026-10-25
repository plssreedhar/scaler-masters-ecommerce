package com.scaler.ecom.user.dto;

import com.scaler.ecom.user.domain.Address;

public record AddressResponse(Long id, String label, String recipientName, String phone, String line1, String line2,
                              String city, String state, String postalCode, String country, boolean defaultAddress) {

    public static AddressResponse from(Address a) {
        return new AddressResponse(a.getId(), a.getLabel(), a.getRecipientName(), a.getPhone(), a.getLine1(),
                a.getLine2(), a.getCity(), a.getState(), a.getPostalCode(), a.getCountry(), a.isDefaultAddress());
    }
}
