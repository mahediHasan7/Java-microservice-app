package org.mahedi.payment.service;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import lombok.RequiredArgsConstructor;
import org.mahedi.payment.dto.CreatePaymentRequest;
import org.mahedi.payment.dto.PaymentResponse;
import org.mahedi.payment.entity.Payment;
import org.mahedi.payment.enums.PaymentStatus;
import org.mahedi.payment.exception.PaymentFailedException;
import org.mahedi.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final StripeClient stripeClient;
    private final PaymentRepository repository;

    @Override
    @Transactional
    public PaymentResponse createPayment(CreatePaymentRequest req) {
        UUID orderId = req.getOrderId();
        return repository.findByOrderId(orderId)
                .map(payment -> toResponse(payment, null))
                .orElseGet(() -> createNewIntent(req));
    }

    private PaymentResponse createNewIntent(CreatePaymentRequest req) {
        try {
            UUID orderId = req.getOrderId();
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(req.getTotalAmount())
                    .setCurrency(req.getCurrency().toLowerCase())
                    .setDescription("Order " + orderId)
                    .putMetadata("orderId", orderId.toString())
                    .setAutomaticPaymentMethods(
                            PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                    .setEnabled(true)
                                    .build()
                    )
                    .build();

            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey("order-" + orderId)
                    .build();

            PaymentIntent intent = stripeClient.paymentIntents().create(params, options);

            Payment payment = new Payment();
            payment.setOrderId(orderId);
            payment.setStripePaymentIntentId(intent.getId());
            payment.setAmount(req.getTotalAmount());
            payment.setCurrency(req.getCurrency());
            payment.setCustomerEmail(req.getCustomerEmail());
            payment.setStatus(PaymentStatus.CREATED);
            repository.save(payment);

            return toResponse(payment, intent.getClientSecret());

        } catch (StripeException e) {
            throw new PaymentFailedException(e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public void handleSucceeded(String paymentIntentId, String eventId) {
        Payment payment = repository.findByStripePaymentIntentId(paymentIntentId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found: " + paymentIntentId));
        // Skip processing if this event ID was already handled, as Stripe may resend webhook events during retries.
        if (Objects.equals(eventId, payment.getStripeEventId())) return;
        payment.setStatus(PaymentStatus.SUCCEEDED);
        payment.setStripeEventId(eventId);
        repository.save(payment);
    }

    @Override
    @Transactional
    public void handleFailed(String paymentIntentId, String eventId) {
        Payment payment = repository.findByStripePaymentIntentId(paymentIntentId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found: " + paymentIntentId));
        if (Objects.equals(eventId, payment.getStripeEventId())) return;
        payment.setStatus(PaymentStatus.FAILED);
        payment.setStripeEventId(eventId);
        repository.save(payment);
    }

    @Override
    @Transactional
    public PaymentResponse refund(UUID orderId) throws StripeException {
        Payment payment = repository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found for order: " + orderId));

        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return toResponse(payment, null);
        }

        stripeClient.refunds().create(
                RefundCreateParams.builder()
                        .setPaymentIntent(payment.getStripePaymentIntentId())
                        .build()
        );

        payment.setStatus(PaymentStatus.REFUNDED);
        repository.save(payment);
        return toResponse(payment, null);
    }

    @Override
    public PaymentResponse getPaymentByOrderId(UUID orderId) {
        Payment payment = repository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found for order: " + orderId));
        return toResponse(payment, null);
    }

    private PaymentResponse toResponse(Payment payment, String clientSecret) {
        return new PaymentResponse(
                payment.getOrderId(),
                payment.getStripePaymentIntentId(),
                clientSecret,
                payment.getStatus().name(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getCustomerEmail()
        );
    }
}