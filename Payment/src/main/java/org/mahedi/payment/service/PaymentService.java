package org.mahedi.payment.service;

import com.stripe.exception.StripeException;
import org.mahedi.payment.dto.PaymentResponse;
import org.mahedi.payment.event.PaymentEvents.PaymentRequestedEvent;

import java.util.UUID;

public interface PaymentService {

    /** Called by the RabbitMQ listener when an order is created and stock is reserved. */
    void initiatePayment(PaymentRequestedEvent event);

    /** Called by the Stripe webhook when a checkout session was paid. */
    void handlePaid(String sessionId, String paymentIntentId);

    /** Called by the Stripe webhook when a session expired or an async payment failed. */
    void handleUnpaid(String sessionId, String reason);

    PaymentResponse refund(UUID orderId) throws StripeException;

    PaymentResponse getPaymentByOrderId(UUID orderId);

    String getCheckoutUrl(UUID orderId);

    void syncWithStripe(String sessionId) throws StripeException;
}