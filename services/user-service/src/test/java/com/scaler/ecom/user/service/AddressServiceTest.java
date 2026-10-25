package com.scaler.ecom.user.service;

import com.scaler.ecom.user.domain.Address;
import com.scaler.ecom.user.dto.AddressRequest;
import com.scaler.ecom.user.dto.AddressResponse;
import com.scaler.ecom.user.exception.AddressNotFoundException;
import com.scaler.ecom.user.repository.AddressRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock AddressRepository repo;
    @InjectMocks AddressService service;

    private static AddressRequest req(boolean makeDefault) {
        return new AddressRequest("Home", "Alice", "+919876543210", "1 Main St", " ", "Kakinada", "AP",
                "533001", "India", makeDefault);
    }

    private static Address existing(long id, boolean isDefault) {
        Address a = new Address(1L);
        a.update("Work", "Alice", "9876543210", "2 Side St", null, "Kakinada", "AP", "533002", "India");
        a.markDefault(isDefault);
        ReflectionTestUtils.setField(a, "id", id);
        return a;
    }

    @Test
    void firstAddressBecomesDefaultEvenIfNotRequested() {
        when(repo.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of());
        when(repo.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));

        AddressResponse r = service.create(1L, req(false));

        assertThat(r.defaultAddress()).isTrue();
        assertThat(r.line2()).isNull();
    }

    @Test
    void newDefaultAddressClearsPreviousDefault() {
        Address old = existing(10L, true);
        when(repo.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of(old));
        when(repo.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));

        AddressResponse r = service.create(1L, req(true));

        assertThat(r.defaultAddress()).isTrue();
        assertThat(old.isDefaultAddress()).isFalse();
    }

    @Test
    void nonDefaultSecondAddressKeepsExistingDefault() {
        Address old = existing(10L, true);
        when(repo.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of(old));
        when(repo.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));

        AddressResponse r = service.create(1L, req(false));

        assertThat(r.defaultAddress()).isFalse();
        assertThat(old.isDefaultAddress()).isTrue();
    }

    @Test
    void cannotSeeAnotherUsersAddress() {
        when(repo.findByIdAndUserId(10L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(2L, 10L)).isInstanceOf(AddressNotFoundException.class);
    }

    @Test
    void updateWithMakeDefaultSwitchesDefault() {
        Address a = existing(10L, true);
        Address b = existing(11L, false);
        when(repo.findByIdAndUserId(11L, 1L)).thenReturn(Optional.of(b));
        when(repo.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of(a, b));

        AddressResponse r = service.update(1L, 11L, req(true));

        assertThat(r.defaultAddress()).isTrue();
        assertThat(a.isDefaultAddress()).isFalse();
        assertThat(r.label()).isEqualTo("Home");
    }

    @Test
    void deletingDefaultPromotesOldestRemaining() {
        Address a = existing(10L, true);
        Address b = existing(11L, false);
        when(repo.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(a));
        when(repo.findByUserIdOrderByIdAsc(1L)).thenReturn(new ArrayList<>(List.of(b)));

        service.delete(1L, 10L);

        verify(repo).delete(a);
        assertThat(b.isDefaultAddress()).isTrue();
    }
}
