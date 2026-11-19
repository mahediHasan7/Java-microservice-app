package org.mahedi.payment.service;

import com.stripe.exception.StripeException;
import org.mahedi.payment.dto.CreatePaymentRequest;
import org.mahedi.payment.dto.PaymentResponse;
import java.util.UUID;

public interface PaymentService {
    PaymentResponse createPayment(CreatePaymentRequest request);
    void handleSucceeded(String paymentIntentId, String eventId);
    void handleFailed(String paymentIntentId, String eventId);
    PaymentResponse refund(UUID orderId) throws StripeException;
    PaymentResponse getPaymentByOrderId(UUID orderId);
}