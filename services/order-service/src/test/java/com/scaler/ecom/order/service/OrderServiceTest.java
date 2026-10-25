package com.scaler.ecom.order.service;

import com.scaler.ecom.order.cart.InMemoryCartStore;
import com.scaler.ecom.order.client.AddressSnapshot;
import com.scaler.ecom.order.client.ProductClient;
import com.scaler.ecom.order.client.ProductSnapshot;
import com.scaler.ecom.order.client.UserClient;
import com.scaler.ecom.order.domain.Order;
import com.scaler.ecom.order.domain.OrderStatus;
import com.scaler.ecom.order.domain.PaymentMethod;
import com.scaler.ecom.order.domain.ShippingAddress;
import com.scaler.ecom.order.dto.CheckoutRequest;
import com.scaler.ecom.order.dto.OrderResponse;
import com.scaler.ecom.order.event.OrderCancelledEvent;
import com.scaler.ecom.order.event.OrderCreatedEvent;
import com.scaler.ecom.order.exception.CartException;
import com.scaler.ecom.order.exception.CheckoutConflictException;
import com.scaler.ecom.order.exception.InvalidStatusTransitionException;
import com.scaler.ecom.order.exception.OrderNotFoundException;
import com.scaler.ecom.order.repository.OrderRepository;
import com.scaler.ecom.order.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OrderServiceTest {

    private static final AuthenticatedUser ALICE = new AuthenticatedUser(1L, "alice@example.com", "CUSTOMER");
    private static final AuthenticatedUser BOB = new AuthenticatedUser(2L, "bob@example.com", "CUSTOMER");
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(9L, "admin@ecom.local", "ADMIN");
    private static final ProductSnapshot LAMP = new ProductSnapshot(10L, "SKU-10", "Lamp", new BigDecimal("499.50"), 5, null);
    private static final AddressSnapshot HOME = new AddressSnapshot(7L, "Alice", "9876543210", "1 Main St", null,
            "Kakinada", "AP", "533001", "India");

    private final OrderRepository repo = mock(OrderRepository.class);
    private final InMemoryCartStore cart = new InMemoryCartStore();
    private final ProductClient productClient = mock(ProductClient.class);
    private final UserClient userClient = mock(UserClient.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private OrderService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager txm = mock(PlatformTransactionManager.class);
        when(txm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service = new OrderService(repo, cart, productClient, userClient, events, txm,
                Clock.fixed(Instant.parse("2026-10-27T10:00:00Z"), ZoneOffset.UTC));
        when(repo.saveAndFlush(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", 100L);
            return o;
        });
    }

    private static Order existingOrder(Long userId, OrderStatus status) {
        Order o = Order.place(userId, PaymentMethod.CARD,
                new ShippingAddress("A", "9876543210", "l1", null, "c", "s", "p", "India"), null,
                LocalDateTime.of(2026, 10, 27, 9, 0));
        o.addItem(10L, "SKU-10", "Lamp", new BigDecimal("499.50"), 1);
        ReflectionTestUtils.setField(o, "id", 100L);
        ReflectionTestUtils.setField(o, "status", status);
        return o;
    }

    @Test
    void checkoutWithEmptyCartFails() {
        assertThatThrownBy(() -> service.checkout(1L, new CheckoutRequest(7L, PaymentMethod.UPI), null, "Bearer t"))
                .isInstanceOf(CartException.class);
    }

    @Test
    void checkoutRejectsOutOfStockItemsWithDetails() {
        cart.setQuantity(1L, 10L, 6);
        when(productClient.getProducts(anyCollection())).thenReturn(Map.of(10L, LAMP));

        assertThatThrownBy(() -> service.checkout(1L, new CheckoutRequest(7L, PaymentMethod.UPI), null, "Bearer t"))
                .isInstanceOfSatisfying(CheckoutConflictException.class,
                        e -> assertThat(e.getProblems()).singleElement().asString().contains("only 5 in stock"));
        verifyNoInteractions(userClient);
    }

    @Test
    void checkoutSnapshotsPricesAndAddressAndPublishesEvent() {
        cart.setQuantity(1L, 10L, 2);
        when(productClient.getProducts(anyCollection())).thenReturn(Map.of(10L, LAMP));
        when(userClient.getMyAddress(7L, "Bearer t")).thenReturn(HOME);

        OrderService.CheckoutResult r = service.checkout(1L, new CheckoutRequest(7L, PaymentMethod.UPI), "key-1",
                "Bearer t");

        OrderResponse o = r.order();
        assertThat(r.replayed()).isFalse();
        assertThat(o.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(o.totalAmount()).isEqualByComparingTo("999.00");
        assertThat(o.shippingAddress().city()).isEqualTo("Kakinada");
        assertThat(o.items()).singleElement().satisfies(i -> {
            assertThat(i.name()).isEqualTo("Lamp");
            assertThat(i.quantity()).isEqualTo(2);
        });
        ArgumentCaptor<OrderCreatedEvent> evt = ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(events).publishEvent(evt.capture());
        assertThat(evt.getValue().orderId()).isEqualTo(100L);
        assertThat(evt.getValue().totalAmount()).isEqualByComparingTo("999.00");
        assertThat(evt.getValue().paymentMethod()).isEqualTo("UPI");
    }

    @Test
    void checkoutWithSeenIdempotencyKeyReturnsOriginalWithoutSideEffects() {
        Order existing = existingOrder(1L, OrderStatus.PENDING_PAYMENT);
        when(repo.findByUserIdAndIdempotencyKey(1L, "key-1")).thenReturn(Optional.of(existing));

        OrderService.CheckoutResult r = service.checkout(1L, new CheckoutRequest(7L, PaymentMethod.UPI), "key-1",
                "Bearer t");

        assertThat(r.replayed()).isTrue();
        assertThat(r.order().id()).isEqualTo(100L);
        verifyNoInteractions(productClient, userClient, events);
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void customerCanCancelOwnPendingOrder() {
        Order o = existingOrder(1L, OrderStatus.PENDING_PAYMENT);
        when(repo.findWithItemsById(100L)).thenReturn(Optional.of(o));

        OrderResponse r = service.cancel(100L, ALICE, null);

        assertThat(r.status()).isEqualTo(OrderStatus.CANCELLED);
        ArgumentCaptor<OrderCancelledEvent> evt = ArgumentCaptor.forClass(OrderCancelledEvent.class);
        verify(events).publishEvent(evt.capture());
        assertThat(evt.getValue().previousStatus()).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void customerCannotSeeOrCancelSomeoneElsesOrder() {
        when(repo.findWithItemsById(100L)).thenReturn(Optional.of(existingOrder(1L, OrderStatus.PENDING_PAYMENT)));

        assertThatThrownBy(() -> service.get(100L, BOB)).isInstanceOf(OrderNotFoundException.class);
        assertThatThrownBy(() -> service.cancel(100L, BOB, null)).isInstanceOf(OrderNotFoundException.class);
        assertThat(service.get(100L, ADMIN).id()).isEqualTo(100L);
    }

    @Test
    void shippedOrderCannotBeCancelled() {
        when(repo.findWithItemsById(100L)).thenReturn(Optional.of(existingOrder(1L, OrderStatus.SHIPPED)));

        assertThatThrownBy(() -> service.cancel(100L, ALICE, "changed mind"))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void adminCanShipPaidOrderButNotUnpaidOne() {
        when(repo.findById(100L)).thenReturn(Optional.of(existingOrder(1L, OrderStatus.PAID)));
        assertThat(service.updateFulfilmentStatus(100L, OrderStatus.SHIPPED, null).status())
                .isEqualTo(OrderStatus.SHIPPED);

        when(repo.findById(101L)).thenReturn(Optional.of(existingOrder(1L, OrderStatus.PENDING_PAYMENT)));
        assertThatThrownBy(() -> service.updateFulfilmentStatus(101L, OrderStatus.SHIPPED, null))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void adminCannotSetPaymentStatesManually() {
        assertThatThrownBy(() -> service.updateFulfilmentStatus(100L, OrderStatus.PAID, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void paymentCompletedMarksPaidAndIsIdempotent() {
        Order o = existingOrder(1L, OrderStatus.PENDING_PAYMENT);
        when(repo.findById(100L)).thenReturn(Optional.of(o));

        service.onPaymentCompleted(100L, "pay_123");
        service.onPaymentCompleted(100L, "pay_123"); // redelivered

        assertThat(o.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(o.getPaymentReference()).isEqualTo("pay_123");
        assertThat(o.getHistory()).hasSize(2);
    }

    @Test
    void paymentFailedOnlyAffectsPendingOrders() {
        Order pending = existingOrder(1L, OrderStatus.PENDING_PAYMENT);
        Order cancelled = existingOrder(1L, OrderStatus.CANCELLED);
        when(repo.findById(100L)).thenReturn(Optional.of(pending));
        when(repo.findById(101L)).thenReturn(Optional.of(cancelled));

        service.onPaymentFailed(100L, "card declined");
        service.onPaymentFailed(101L, "card declined");
        service.onPaymentFailed(999L, "unknown order is ignored");

        assertThat(pending.getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }
}
