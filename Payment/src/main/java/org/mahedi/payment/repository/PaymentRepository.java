package org.mahedi.payment.repository;

import org.mahedi.payment.entity.Payment;
import org.mahedi.payment.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByOrderId(UUID orderId);
    boolean existsByOrderId(UUID orderId);
    Optional<Payment> findByStripeSessionId(String stripeSessionId);
    List<Payment> findByStatus(PaymentStatus status);
}