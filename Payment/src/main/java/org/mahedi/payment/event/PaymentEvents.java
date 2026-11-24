package org.mahedi.payment.event;

import java.util.UUID;

public final class PaymentEvents {

    private PaymentEvents() {
    }

    /** Consumed: published by the order service after stock is reserved. totalAmount is in minor units (cents). */
    public record PaymentRequestedEvent(UUID orderId, Long totalAmount, String currency, String customerEmail) {
    }

    /** Published: payment link is ready. */
    public record PaymentSessionCreatedEvent(UUID orderId, String checkoutUrl) {
    }

    /** Published: payment completed. */
    public record PaymentSucceededEvent(UUID orderId) {
    }

    /** Published: payment failed or expired. Order service should cancel and release stock. */
    public record PaymentFailedEvent(UUID orderId, String reason) {
    }

    /** Published: payment refunded. */
    public record PaymentRefundedEvent(UUID orderId) {
    }
}