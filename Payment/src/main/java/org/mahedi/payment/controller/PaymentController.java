package org.mahedi.payment.controller;

import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.payment.dto.PaymentResponse;
import org.mahedi.payment.service.PaymentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService service;

    @Value("${stripe.webhook-secret}")
    private String webhookSecret;

    // Payments are created by the order.created event (see OrderEventsListener),
    // not through a public POST endpoint.

    @GetMapping("/{orderId}")
    public ResponseEntity<PaymentResponse> getByOrderId(@PathVariable UUID orderId) {
        return ResponseEntity.ok(service.getPaymentByOrderId(orderId));
    }

    /**
     * Open this in a browser to pay. It only redirects to the Stripe-hosted page
     * that was created when the order event was consumed; it never creates anything.
     */
    @GetMapping("/{orderId}/checkout")
    public RedirectView checkout(@PathVariable UUID orderId) {
        return new RedirectView(service.getCheckoutUrl(orderId));
    }

    @PostMapping("/{orderId}/refund")
    public ResponseEntity<PaymentResponse> refund(@PathVariable UUID orderId) throws StripeException {
        return ResponseEntity.ok(service.refund(orderId));
    }

    /**
     * The webhook method is called when Stripe sends a webhook event to the /payments/webhook endpoint.
     * It verifies the signature of the incoming request using the Stripe webhook secret.
     * Depending on the event type, it calls the appropriate method in the PaymentService to handle paid or unpaid events.
     * for example, if the event type is "checkout.session.completed" or "checkout.session.async_payment_succeeded", it calls handlePaid.
     * If the event type is "checkout.session.expired" or "checkout.session.async_payment_failed", it calls handleUnpaid.
     * If the signature verification fails, it returns a 400 response with an "invalid signature" message.
     * <p>
     * Note: for local testing, we have to set up a Stripe CLI tunnel to forward webhook events to our local server.
     * command for Windows PowerShell: stripe listen --all-snapshot --forward-to localhost:8082/payments/webhook
     * It will return a webhook secret that we need to set in the application.properties file as stripe.webhook-secret.
     * <p>
     * The flow, Stripe --> Stripe CLI --> localhost:8082/payments/webhook -->
     * PaymentService.handlePaid() or PaymentService.handleUnpaid() --> PaymentRepository.save() --> RabbitMQ event published
     * <p>
     * If the CLI is not running, the success redirect and PaymentReconciliationJob still confirm the payment
     * through PaymentService.syncWithStripe().
     */
    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {

        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            return ResponseEntity.status(400).body("invalid signature");
        }

        String eventType = event.getType();

        log.info("Stripe event received: {}", eventType);

        switch (eventType) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" -> {
                Session session = extractSession(event);
                if ("paid".equals(session.getPaymentStatus())) {
                    service.handlePaid(session.getId(), session.getPaymentIntent());
                } else {
                    log.warn("Stripe session {} is not paid, status: {}", session.getId(), session.getPaymentStatus());
                }
            }
            case "checkout.session.expired", "checkout.session.async_payment_failed" ->
                    service.handleUnpaid(extractSession(event).getId(), eventType);

            default -> log.info("Ignoring Stripe event type {}", eventType);
        }

        return ResponseEntity.ok("received");
    }

    /**
     * Stripe redirects the browser here after checkout. The browser itself is never trusted:
     * we ask Stripe for the real session status (syncWithStripe) and apply it. This makes the
     * flow work even when the webhook / Stripe CLI is not running. If Stripe cannot be reached,
     * the webhook or PaymentReconciliationJob will catch up later.
     */
    @GetMapping("/success")
    public ResponseEntity<String> success(@RequestParam("session_id") String sessionId) {
        try {
            service.syncWithStripe(sessionId);
        } catch (StripeException e) {
            log.warn("Could not sync session {} on redirect; webhook/reconciler will catch up", sessionId, e);
        }
        return ResponseEntity.ok("Payment submitted, session: " + sessionId);
    }

    @GetMapping("/cancel")
    public ResponseEntity<String> cancel() {
        return ResponseEntity.ok("Payment cancelled");
    }

    /**
     * The extractSession method is a helper function that extracts the Stripe Session object from the incoming Stripe event.
     * It uses the EventDataObjectDeserializer to deserialize the event data into a Session object.
     * If deserialization fails, it throws an IllegalStateException with an appropriate error message.
     */
    private Session extractSession(Event event) {
        EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
        StripeObject object = deserializer.getObject().orElseGet(() -> {
            // Fallback when the webhook API version differs from the SDK's pinned version.
            try {
                return deserializer.deserializeUnsafe();
            } catch (EventDataObjectDeserializationException e) {
                throw new IllegalStateException("Could not deserialize Stripe event " + event.getId(), e);
            }
        });
        return (Session) object;
    }

}