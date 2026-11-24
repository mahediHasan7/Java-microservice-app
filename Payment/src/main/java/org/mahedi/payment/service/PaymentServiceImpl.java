package org.mahedi.payment.service;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.payment.dto.PaymentResponse;
import org.mahedi.payment.entity.Payment;
import org.mahedi.payment.enums.PaymentStatus;
import org.mahedi.payment.event.PaymentEvents.PaymentRequestedEvent;
import org.mahedi.payment.event.PaymentEvents.PaymentFailedEvent;
import org.mahedi.payment.event.PaymentEvents.PaymentRefundedEvent;
import org.mahedi.payment.event.PaymentEvents.PaymentSessionCreatedEvent;
import org.mahedi.payment.event.PaymentEvents.PaymentSucceededEvent;
import org.mahedi.payment.exception.PaymentFailedException;
import org.mahedi.payment.messaging.publisher.PaymentEventPublisher;
import org.mahedi.payment.config.RabbitMQConfig;
import org.mahedi.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/*
    High-level flow of payment service:

    1. Receive order created event from RabbitMQ.
    2. Create a Stripe Checkout Session and save the session ID and checkout URL in the database.
    3. Publish a payment session created event to RabbitMQ with the checkout URL.
    4. User completes payment on Stripe-hosted checkout page.
    5. Stripe sends a webhook to the payment service indicating payment success or failure.
    6. Update payment status in the database and publish payment succeeded or failed event to RabbitMQ.
    7. Order service listens for payment succeeded or failed events and updates order status accordingly
 */

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final StripeClient stripeClient;
    private final PaymentRepository repository;
    private final PaymentEventPublisher paymentEventPublisher;

    @Value("${payment.success-url:http://localhost:8082/payments/success}")
    private String successUrl;

    @Value("${payment.cancel-url:http://localhost:8082/payments/cancel}")
    private String cancelUrl;

    // Stripe requires a Checkout Session to live for at least 30 minutes.
    @Value("${payment.checkout-expiry-minutes:31}")
    private long checkoutExpiryMinutes;


    /**
        The initiatePayment is called when an order. created event is received.
        The method first checks whether a payment already exists for the order (idempotency).
        If the order data is invalid, a PaymentFailedEvent may be published to RabbitMQ.
        Otherwise, it creates a Stripe Checkout Session, saves the Stripe session ID,
        checkout URL, and CREATED status in the database, and may publish a
        PaymentSessionCreatedEvent so the order service can access the checkout URL.

        Transactional ensures that the database operations are atomic, meaning that either all operations succeed or none do.
     */
    @Override
    @Transactional
    public void initiatePayment(PaymentRequestedEvent evt) {
        UUID orderId = evt.orderId();

        // RabbitMQ delivers at-least-once, so the consumer must be idempotent.
        if (repository.existsByOrderId(orderId)) {
            log.info("Payment already exists for order {}, ignoring duplicate event", orderId);
            return;
        }

        if (evt.totalAmount() == null || evt.totalAmount() <= 0 || evt.currency() == null) {
            log.error("Invalid order.created event for order {}: {}", orderId, evt);
            PaymentFailedEvent paymentFailedEvent = new PaymentFailedEvent(orderId, "Invalid amount or currency");
            paymentEventPublisher.publish(RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY, paymentFailedEvent);
            return;
        }

        Payment payment = new Payment();
        payment.setOrderId(orderId);
        payment.setAmount(evt.totalAmount());
        payment.setCurrency(evt.currency());
        payment.setCustomerEmail(evt.customerEmail());

        try {
            // Constructs a SessionCreateParams object with the necessary parameters for creating a Stripe Checkout Session.
            SessionCreateParams.Builder builder = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setClientReferenceId(orderId.toString())
                    .setExpiresAt(Instant.now().plusSeconds(checkoutExpiryMinutes * 60).getEpochSecond())
                    .setSuccessUrl(successUrl + "?session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(cancelUrl)
                    .putMetadata("orderId", orderId.toString())
                    .addLineItem(
                            SessionCreateParams.LineItem.builder()
                                    .setQuantity(1L)
                                    .setPriceData(
                                            SessionCreateParams.LineItem.PriceData.builder()
                                                    .setCurrency(evt.currency().toLowerCase())
                                                    .setUnitAmount(evt.totalAmount()) // minor units (cents)
                                                    .setProductData(
                                                            SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                    .setName("Order " + orderId)
                                                                    .build()
                                                    )
                                                    .build()
                                    )
                                    .build()
                    );

            if (evt.customerEmail() != null && !evt.customerEmail().isBlank()) {
                builder.setCustomerEmail(evt.customerEmail());
            }

            // It creates a RequestOptions object with an idempotency key to prevent duplicate Checkout Sessions if Stripe receives the same request twice.
            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey("checkout-" + orderId)
                    .build();

            // Call Stripe and create the actual Checkout Session. The session contains the URL that the user will be redirected to for payment.
            // If duplicate requests with same orderId are sent, Stripe will return the same session due to the idempotency key.
            Session session = stripeClient.checkout()
                    .sessions()
                    .create(builder.build(), options);

            payment.setStripeSessionId(session.getId());
            payment.setCheckoutUrl(session.getUrl());
            payment.setStatus(PaymentStatus.CREATED);
            repository.save(payment);

            PaymentSessionCreatedEvent sessionCreatedEvent = new PaymentSessionCreatedEvent(orderId, session.getUrl());
            paymentEventPublisher.publish(RabbitMQConfig.PAYMENT_SESSION_CREATED_ROUTING_KEY, sessionCreatedEvent);


        } catch (StripeException e) {
            log.error("Stripe checkout session creation failed for order {}", orderId, e);
            payment.setStatus(PaymentStatus.FAILED);
            repository.save(payment);

            PaymentFailedEvent paymentFailedEvent = new PaymentFailedEvent(orderId, e.getMessage());
            paymentEventPublisher.publish(RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY, paymentFailedEvent);
        }

    }


    /**
     The syncWithStripe method asks Stripe directly for the current state of a Checkout Session
     and applies it locally by reusing handlePaid / handleUnpaid.
     It is called from the success redirect and from the reconciliation job, so a payment is
     still confirmed when the webhook (Stripe CLI locally) never arrives.
     The status always comes from Stripe's API, never from the browser, and both handlers are
     idempotent, so calling this together with a real webhook is safe.
     */
    @Override
    @Transactional
    public void syncWithStripe(String sessionId) throws StripeException {
        Session session = stripeClient.checkout().sessions().retrieve(sessionId);

        if ("paid".equals(session.getPaymentStatus())) {
            handlePaid(session.getId(), session.getPaymentIntent());
        } else if ("expired".equals(session.getStatus())) {
            handleUnpaid(session.getId(), "Checkout session expired");
        }
        // otherwise the session is still open or the payment is still processing: leaving it alone
    }

    /**
        The handlePaid method is called when Stripe sends a webhook indicating that a payment has been successfully completed.
        It retrieves the corresponding Payment entity from the database using the Stripe session ID.
        If the payment is found and its status is not already SUCCEEDED or REFUNDED, it updates the status to SUCCEEDED,
        saves the payment, and publishes a PaymentSucceededEvent to RabbitMQ.
     */
    @Override
    @Transactional
    public void handlePaid(String sessionId, String paymentIntentId) {
        Payment payment = repository.findByStripeSessionId(sessionId).orElse(null);
        if (payment == null) {
            log.warn("Received paid webhook for unknown checkout session {}", sessionId);
            return;
        }

        // State-based idempotency: Stripe may deliver the same event several times.
        if (payment.getStatus() == PaymentStatus.SUCCEEDED || payment.getStatus() == PaymentStatus.REFUNDED) {
            return;
        }

        payment.setStatus(PaymentStatus.SUCCEEDED);
        payment.setStripePaymentIntentId(paymentIntentId); // needed later for refunds
        repository.save(payment);

        PaymentSucceededEvent paymentSucceededEvent = new PaymentSucceededEvent(payment.getOrderId());
        paymentEventPublisher.publish(RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY, paymentSucceededEvent);
    }

    /**
        The handleUnpaid method is called when Stripe sends a webhook indicating that a payment has failed or expired.
        It retrieves the corresponding Payment entity from the database using the Stripe session ID.
        If the payment is found and its status is still CREATED, it updates the status to EXPIRED,
        saves the payment, and publishes a PaymentFailedEvent to RabbitMQ.
     */
    @Override
    @Transactional
    public void handleUnpaid(String sessionId, String eventType) {
        Payment payment = repository.findByStripeSessionId(sessionId).orElse(null);
        if (payment == null) {
            log.warn("Received unpaid webhook for unknown checkout session {}", sessionId);
            return;
        }

        // Ignore payments that have already moved beyond the initial CREATED state. Stripe may deliver the same event several times
        if (payment.getStatus() != PaymentStatus.CREATED) {
            return;
        }

        payment.setStatus(PaymentStatus.EXPIRED);
        repository.save(payment);

        // Publish a PaymentFailedEvent to RabbitMQ
        PaymentFailedEvent paymentFailedEvent = new PaymentFailedEvent(payment.getOrderId(), eventType);
        paymentEventPublisher.publish(RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY, paymentFailedEvent);
    }


    /**
        The refund method is called to initiate a refund for a payment associated with a specific order ID.
        It retrieves the corresponding Payment entity from the database. If the payment is not found or is not in a state that allows refunds,
        it throws a PaymentFailedException. If the payment is eligible for a refund, it calls the Stripe API to create a refund,
        updates the payment status to REFUNDED, saves the payment, and publishes a PaymentRefundedEvent to RabbitMQ.
     */
    @Override
    @Transactional
    public PaymentResponse refund(UUID orderId) throws StripeException {
        Payment payment = repository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found for order: " + orderId));

        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return toResponse(payment);
        }
        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw new PaymentFailedException(
                    "Only succeeded payments can be refunded. Current status: " + payment.getStatus());
        }


        stripeClient.refunds().create(
                RefundCreateParams.builder()
                        .setPaymentIntent(payment.getStripePaymentIntentId())
                        .build(),
                RequestOptions.builder()
                        .setIdempotencyKey("refund-" + orderId)
                        .build()
        );

        payment.setStatus(PaymentStatus.REFUNDED);
        repository.save(payment);

        PaymentRefundedEvent paymentRefundedEvent = new PaymentRefundedEvent(payment.getOrderId());
        paymentEventPublisher.publish(RabbitMQConfig.PAYMENT_REFUNDED_ROUTING_KEY, paymentRefundedEvent);

        return toResponse(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByOrderId(UUID orderId) {
        Payment payment = repository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found for order: " + orderId));
        return toResponse(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public String getCheckoutUrl(UUID orderId) {
        Payment payment = repository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentFailedException("Payment not found for order: " + orderId));

        if (payment.getStatus() != PaymentStatus.CREATED || payment.getCheckoutUrl() == null) {
            throw new PaymentFailedException(
                    "Order " + orderId + " is not awaiting payment. Current status: " + payment.getStatus());
        }
        return payment.getCheckoutUrl();
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getOrderId(),
                payment.getStripePaymentIntentId(),
                payment.getStatus().name(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getCustomerEmail()
        );
    }
}