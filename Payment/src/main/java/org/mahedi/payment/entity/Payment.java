package org.mahedi.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.mahedi.payment.enums.PaymentStatus;

import java.util.UUID;

@Entity
@Table(name = "payments")
@Getter
@Setter
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    // Stripe Checkout Session id (cs_...). Used to match webhook events to a payment.
    // Nullable: a payment that failed before Stripe created a session has none.
    @Column(name = "stripe_session_id", unique = true)
    private String stripeSessionId;

    // Hosted payment page URL. Stripe URLs can be long, so allow extra length.
    @Column(name = "checkout_url", length = 2048)
    private String checkoutUrl;

    // Filled in when the session is paid (needed for refunds).
    private String stripePaymentIntentId;

    private Long amount;
    private String currency;
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
}