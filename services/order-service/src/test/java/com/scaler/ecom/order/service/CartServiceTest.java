package com.scaler.ecom.order.service;

import com.scaler.ecom.order.cart.InMemoryCartStore;
import com.scaler.ecom.order.client.ProductClient;
import com.scaler.ecom.order.client.ProductSnapshot;
import com.scaler.ecom.order.config.CartProperties;
import com.scaler.ecom.order.dto.CartResponse;
import com.scaler.ecom.order.exception.CartException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CartServiceTest {

    private final InMemoryCartStore store = new InMemoryCartStore();
    private final ProductClient productClient = mock(ProductClient.class);
    private CartService service;

    private static final ProductSnapshot LAMP = new ProductSnapshot(10L, "SKU-10", "Lamp", new BigDecimal("499.50"), 5, null);
    private static final ProductSnapshot BOOK = new ProductSnapshot(11L, "SKU-11", "Book", new BigDecimal("250.00"), 1, null);

    @BeforeEach
    void setUp() {
        service = new CartService(store, productClient, new CartProperties(Duration.ofDays(30), 10, 3));
        when(productClient.getProducts(anyCollection())).thenReturn(Map.of(10L, LAMP, 11L, BOOK));
    }

    @Test
    void viewPricesLinesAndSubtotal() {
        store.setQuantity(1L, 10L, 2);
        store.setQuantity(1L, 11L, 1);

        CartResponse cart = service.view(1L);

        assertThat(cart.subtotal()).isEqualByComparingTo("1249.00");
        assertThat(cart.totalQuantity()).isEqualTo(3);
        assertThat(cart.checkoutReady()).isTrue();
    }

    @Test
    void viewFlagsOutOfStockAndRemovedProducts() {
        store.setQuantity(1L, 11L, 3);   // only 1 in stock
        store.setQuantity(1L, 99L, 1);   // not in catalog

        CartResponse cart = service.view(1L);

        assertThat(cart.checkoutReady()).isFalse();
        assertThat(cart.items()).extracting(CartResponse.Line::problem)
                .containsExactly("Only 1 in stock", "No longer available");
    }

    @Test
    void emptyCartIsNotCheckoutReady() {
        assertThat(service.view(1L).checkoutReady()).isFalse();
    }

    @Test
    void setItemRejectsUnknownProduct() {
        assertThatThrownBy(() -> service.setItem(1L, 99L, 1)).isInstanceOf(CartException.class);
        assertThat(store.get(1L)).isEmpty();
    }

    @Test
    void setItemEnforcesQuantityAndDistinctLimits() {
        assertThatThrownBy(() -> service.setItem(1L, 10L, 11)).isInstanceOf(CartException.class);

        store.setQuantity(1L, 1L, 1);
        store.setQuantity(1L, 2L, 1);
        store.setQuantity(1L, 3L, 1);
        assertThatThrownBy(() -> service.setItem(1L, 10L, 1)).hasMessageContaining("at most 3");
    }

    @Test
    void setItemThenRemove() {
        service.setItem(1L, 10L, 2);
        assertThat(store.get(1L)).containsEntry(10L, 2);

        service.removeItem(1L, 10L);
        assertThat(store.get(1L)).isEmpty();
    }
}
