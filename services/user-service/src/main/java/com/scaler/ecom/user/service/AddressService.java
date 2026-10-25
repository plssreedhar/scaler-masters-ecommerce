package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.Address;
import com.scaler.ecom.user.dto.AddressRequest;
import com.scaler.ecom.user.dto.AddressResponse;
import com.scaler.ecom.user.exception.AddressNotFoundException;
import com.scaler.ecom.user.repository.AddressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Address book rules: a user's first address becomes default automatically; at most one default;
 * deleting the default promotes the oldest remaining address. Addresses of other users are invisible (404).
 */
@Service
public class AddressService {

    private final AddressRepository addressRepository;

    public AddressService(AddressRepository addressRepository) {
        this.addressRepository = addressRepository;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> list(Long userId) {
        return addressRepository.findByUserIdOrderByIdAsc(userId).stream().map(AddressResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AddressResponse get(Long userId, Long addressId) {
        return AddressResponse.from(load(userId, addressId));
    }

    @Transactional
    public AddressResponse create(Long userId, AddressRequest req) {
        List<Address> existing = addressRepository.findByUserIdOrderByIdAsc(userId);
        Address address = new Address(userId);
        apply(address, req);
        boolean makeDefault = req.makeDefault() || existing.isEmpty();
        address.markDefault(makeDefault);
        if (makeDefault) {
            existing.forEach(a -> a.markDefault(false));
        }
        return AddressResponse.from(addressRepository.save(address));
    }

    @Transactional
    public AddressResponse update(Long userId, Long addressId, AddressRequest req) {
        Address address = load(userId, addressId);
        apply(address, req);
        if (req.makeDefault() && !address.isDefaultAddress()) {
            addressRepository.findByUserIdOrderByIdAsc(userId).forEach(a -> a.markDefault(a.getId().equals(addressId)));
        }
        return AddressResponse.from(address);
    }

    @Transactional
    public void delete(Long userId, Long addressId) {
        Address address = load(userId, addressId);
        addressRepository.delete(address);
        if (address.isDefaultAddress()) {
            addressRepository.findByUserIdOrderByIdAsc(userId).stream()
                    .filter(a -> !a.getId().equals(addressId))
                    .findFirst()
                    .ifPresent(a -> a.markDefault(true));
        }
    }

    private Address load(Long userId, Long addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new AddressNotFoundException(addressId));
    }

    private static void apply(Address a, AddressRequest r) {
        a.update(r.label().trim(), r.recipientName().trim(), r.phone().trim(), r.line1().trim(),
                r.line2() == null || r.line2().isBlank() ? null : r.line2().trim(),
                r.city().trim(), r.state().trim(), r.postalCode().trim(), r.country().trim());
    }
}
