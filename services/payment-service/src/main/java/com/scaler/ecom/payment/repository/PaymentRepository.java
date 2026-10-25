package com.scaler.ecom.payment.repository;

import com.scaler.ecom.payment.domain.Payment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    @EntityGraph(attributePaths = "transactions")
    Optional<Payment> findWithTransactionsByOrderId(Long orderId);
}
