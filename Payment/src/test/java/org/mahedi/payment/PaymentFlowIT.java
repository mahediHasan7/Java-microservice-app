package org.mahedi.payment;

import com.stripe.Stripe;
import com.stripe.StripeClient;
import com.stripe.exception.ApiConnectionException;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mahedi.payment.config.RabbitMQConfig;
import org.mahedi.payment.entity.Payment;
import org.mahedi.payment.enums.PaymentStatus;
import org.mahedi.payment.event.PaymentEvents.PaymentRequestedEvent;
import org.mahedi.payment.repository.PaymentRepository;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


/**
 * Test the payment lifecycle through the three ways the outside world can trigger this service:
 * <p>
 * 1. RabbitMQ    payment.requested  -> create Stripe session -> save payment -> publish session.created / failed
 * 2. HTTP        POST /payments/webhook (signed by Stripe)    -> mark SUCCEEDED -> publish payment.succeeded
 * 3. HTTP        POST /payments/{orderId}/refund              -> call Stripe -> mark REFUNDED -> publish payment.refunded
 * <p>
 * Real: Spring context, controller, service, repository, PostgreSQL, RabbitMQ, webhook signature check.
 * Faked: only Stripe (StripeClient),
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "stripe.secret-key=sk_test_dummy",
        "stripe.webhook-secret=" + PaymentFlowIT.WEBHOOK_SECRET,
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "spring.cloud.config.enabled=false"
})
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class PaymentFlowIT {

    static final String WEBHOOK_SECRET = "whsec_test_secret";
    private static final String PAYMENT_EVENTS_QUEUE = "payment.events.queue";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    MockMvc mockMvc;
    @Autowired
    PaymentRepository paymentRepository;
    @Autowired
    RabbitTemplate rabbitTemplate;
    @Autowired
    AmqpAdmin amqpAdmin;

    // Deep stubs let us verify and capture nested calls like stripeClient.checkout().sessions().create(...), without having to mock each intermediate object.
    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    StripeClient stripeClient;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();

        // One test-only queue that receives EVERY event this service publishes (payment.#),
        // so each test can assert exactly which events were sent, in order.
        Queue queue = new Queue(PAYMENT_EVENTS_QUEUE, false, false, false);
        amqpAdmin.declareQueue(queue);
        amqpAdmin.declareBinding(BindingBuilder.bind(queue)
                .to(new TopicExchange(RabbitMQConfig.PAYMENT_EXCHANGE, true, false))
                .with("payment.#"));
        amqpAdmin.purgeQueue(PAYMENT_EVENTS_QUEUE);
    }

    // =====================================================================
    // 1. RabbitMQ entry point: payment.requested
    // =====================================================================

    @Test
    void paymentRequested_createsStripeSessionSavesPaymentAndPublishesSessionCreated() throws Exception {
        UUID orderId = UUID.randomUUID();
        // only stub the Stripe session creation as return value, not the whole StripeClient, so we can verify the parameters passed to Stripe
        when(stripeClient.checkout().sessions().create(any(SessionCreateParams.class), any(RequestOptions.class)))
                .thenReturn(stripeSession("cs_test_A", "https://checkout.stripe.test/cs_test_A"));

        // mimic the order service published this event which automatically payment service will listen and create a Stripe session, save the payment, and publish a session created event
        publishPaymentRequestEvent(orderId, 2000L);


        // Now since the payment service listened to the payment.requested event, it should have created a Stripe session, saved the payment in the database, and published a payment.session.created event to RabbitMQ. we need to verify that.
        Message event = rabbitTemplate.receive(PAYMENT_EVENTS_QUEUE, 5000);
        assertThat(event).as("expected an event on the payment exchange").isNotNull();
        assertThat(routingKey(event)).isEqualTo(RabbitMQConfig.PAYMENT_SESSION_CREATED_ROUTING_KEY);
        assertThat(body(event)).contains(orderId.toString()).contains("https://checkout.stripe.test/cs_test_A");

        // Verify the payment was saved in the database with the correct details
        Payment payment = awaitPayment(orderId, PaymentStatus.CREATED);
        assertThat(payment.getStripeSessionId()).isEqualTo("cs_test_A");
        assertThat(payment.getCheckoutUrl()).isEqualTo("https://checkout.stripe.test/cs_test_A");
        assertThat(payment.getAmount()).isEqualTo(2000L);
        assertThat(payment.getCurrency()).isEqualTo("usd");

        // verify what we sent to Stripe: the order is the reference, and the idempotency key protects against double sessions
        ArgumentCaptor<SessionCreateParams> params = ArgumentCaptor.forClass(SessionCreateParams.class);
        ArgumentCaptor<RequestOptions> options = ArgumentCaptor.forClass(RequestOptions.class);
        verify(stripeClient.checkout().sessions()).create(params.capture(), options.capture());
        assertThat(params.getValue().getClientReferenceId()).isEqualTo(orderId.toString());
        assertThat(options.getValue().getIdempotencyKey()).isEqualTo("checkout-" + orderId);
    }

    /**
     * we will send the same payment.requested event (Order A) twice, and the payment service should ignore the duplicate and not create a second Stripe session or second payment record. It should also not publish a second session.created event. This tests idempotency of the payment service.
     * <p>
     * Order B is a marker to know when all previous events have been processed, and also it is a unique orderId so payment session and session.created event will be created for it.
     * <p>
     */
    @Test
    void paymentRequested_sameEventPublishedTwice_createsOnlyOnePaymentAndCallsStripeOnce() throws Exception {
        UUID orderAId = UUID.randomUUID();
        UUID orderBId = UUID.randomUUID();
        when(stripeClient.checkout().sessions().create(any(SessionCreateParams.class), any(RequestOptions.class)))
                .thenReturn(
                        stripeSession("cs_test_B1", "https://checkout.stripe.test/cs_test_B1"),
                        stripeSession("cs_test_B2", "https://checkout.stripe.test/cs_test_B2"));

        publishPaymentRequestEvent(orderAId, 2000L);
        publishPaymentRequestEvent(orderAId, 2000L); // duplicate, should be ignored
        publishPaymentRequestEvent(orderBId, 3000L); // marker

        // Wait until Order B is processed; since it is the last message sent, all previous messages have also been processed
        await().atMost(10, SECONDS).until(() -> paymentRepository.findByOrderId(orderBId).isPresent());

        assertThat(paymentRepository.count()).isEqualTo(2);
        // even though there was three payment request event received, the duplicate is ignored, so Stripe is called only twice for three requests.
        verify(stripeClient.checkout().sessions(), times(2))
                .create(any(SessionCreateParams.class), any(RequestOptions.class));
        // Duplicate payment request must not produce an additional session-created event. Hence, we should receive only two session.created events for the two unique orderIds.
        assertThatSessionCreatedEventReceived(); // Order A - first one only
        assertThatSessionCreatedEventReceived(); // Order B
        assertNoMoreEvents(); // no further event expected
    }

    @Test
    void paymentRequested_stripeFails_marksPaymentFailedAndPublishesPaymentFailed() throws Exception {
        UUID orderId = UUID.randomUUID();
        when(stripeClient.checkout().sessions().create(any(SessionCreateParams.class), any(RequestOptions.class)))
                .thenThrow(new ApiConnectionException("stripe down"));

        publishPaymentRequestEvent(orderId, 2000L);

        Message event = assertThatPaymentFailedReceived();
        assertThat(routingKey(event)).isEqualTo(RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY);
        assertThat(body(event)).contains(orderId.toString()).contains("stripe down");

        Payment payment = awaitPayment(orderId, PaymentStatus.FAILED);
        assertThat(payment.getStripeSessionId()).isNull(); // Stripe never created a session
    }

    // =====================================================================
    // 2. HTTP entry point: Stripe webhook
    // =====================================================================

    @Test
    void webhook_checkoutCompleted_marksPaymentSucceededPublishesEventAndIgnoresDuplicateCalls() throws Exception {
        UUID orderId = UUID.randomUUID();
        String sessionId = "cs_test_E";
        String paymentIntentId = "pi_test_E";
        // create a payment in the database with status CREATED, so the webhook can mark it as SUCCEEDED
        savePayment(orderId, PaymentStatus.CREATED, sessionId, null);
        // create a payload and signature for the webhook event
        String payload = checkoutCompletedEvent(sessionId, paymentIntentId);
        String signatureHeader = signatureHeader(payload);

        // send the webhook request with a valid payload and signature, and expect 200 OK
        // postWebhook returns a ResultActions object. This object has a method 'andExpect' that allows us to assert the expected status code of the response.
        // postWebhook runs /payments/webhook endpoint, and it changes the payment status to SUCCEEDED and publish a payment.succeeded event
        postWebhook(payload, signatureHeader).andExpect(status().isOk());

        // Assert: the webhook should have marked the payment as SUCCEEDED and published a success event
        Message event = assertThatPaymentSucceededEventReceived();
        assertThat(routingKey(event)).isEqualTo(RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY);
        assertThat(body(event)).contains(orderId.toString());
        Payment payment = paymentRepository.findByOrderId(orderId).orElseThrow();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getStripePaymentIntentId()).isEqualTo(paymentIntentId); // needed later for the refund

        // Stripe may deliver the same webhook several times: answer 200, but publish nothing new
        postWebhook(payload, signatureHeader).andExpect(status().isOk());
        assertNoMoreEvents();
    }

    @Test
    void webhook_invalidSignature_returns400AndChangesNothingAndNoEvents() throws Exception {
        UUID orderId = UUID.randomUUID();
        savePayment(orderId, PaymentStatus.CREATED, "cs_test_F", null);
        String payload = checkoutCompletedEvent("cs_test_F", "pi_test_F");

        // valid signature looks like, t=1234567890,v1=abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890 (HMAC-SH256 signature of the payload with the webhook secret)
        postWebhook(payload, "t=" + Instant.now().getEpochSecond() + ",v1=not-a-valid-signature")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("invalid signature")));

        assertThat(paymentRepository.findByOrderId(orderId).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.CREATED);
        assertNoMoreEvents();
    }

    // =====================================================================
    // 3. HTTP entry point: refund
    // =====================================================================

    @Test
    void refund_succeededPayment_callsStripeMarksRefundedPublishesEventAndIsIdempotent() throws Exception {
        UUID orderId = UUID.randomUUID();
        String sessionId = "cs_test_G";
        String paymentIntentId = "pi_test_G";
        savePayment(orderId, PaymentStatus.SUCCEEDED, sessionId, paymentIntentId);

        mockMvc.perform(post("/payments/{orderId}/refund", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        ArgumentCaptor<RefundCreateParams> params = ArgumentCaptor.forClass(RefundCreateParams.class);
        ArgumentCaptor<RequestOptions> options = ArgumentCaptor.forClass(RequestOptions.class);
        verify(stripeClient.refunds()).create(params.capture(), options.capture());
        assertThat(params.getValue().getPaymentIntent()).isEqualTo(paymentIntentId);
        assertThat(options.getValue().getIdempotencyKey()).isEqualTo("refund-" + orderId);

        Message event = assertThatPaymentRefundedReceived();
        assertThat(routingKey(event)).isEqualTo(RabbitMQConfig.PAYMENT_REFUNDED_ROUTING_KEY);
        assertThat(body(event)).contains(orderId.toString());
        assertThat(paymentRepository.findByOrderId(orderId).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.REFUNDED);

        // refunding again must not charge Stripe twice or notify twice
        mockMvc.perform(post("/payments/{orderId}/refund", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));
        // runs stripeClient.refunds() only for previous call, not for the second call, hence times(1)
        verify(stripeClient.refunds(), times(1)).create(any(RefundCreateParams.class), any(RequestOptions.class));
        assertNoMoreEvents();
    }

    @Test
    void refund_paymentNotSucceeded_returns400AndNeverCallsStripe() throws Exception {
        UUID orderId = UUID.randomUUID();
        // mocking payment in CREATED state, so refund should not be allowed
        savePayment(orderId, PaymentStatus.CREATED, "cs_test_H", null);

        mockMvc.perform(post("/payments/{orderId}/refund", orderId))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Only succeeded payments can be refunded")));

        verify(stripeClient.refunds(), never()).create(any(RefundCreateParams.class), any(RequestOptions.class));
        assertNoMoreEvents();
    }

    // =====================================================================
    // helpers
    // =====================================================================

    private void publishPaymentRequestEvent(UUID orderId, long amountInCents) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EXCHANGE,
                RabbitMQConfig.PAYMENT_REQUESTED_ROUTING_KEY,
                new PaymentRequestedEvent(orderId, amountInCents, "usd", "user@test.com"));
    }

    private Session stripeSession(String id, String url) {
        Session session = new Session();
        session.setId(id);
        session.setUrl(url);
        return session;
    }

    /**
     * Arranges a payment directly in the database, so tests for later steps don't repeat earlier steps.
     */
    private Payment savePayment(UUID orderId, PaymentStatus status, String sessionId, String paymentIntentId) {
        Payment payment = new Payment();
        payment.setOrderId(orderId);
        payment.setStripeSessionId(sessionId);
        payment.setStripePaymentIntentId(paymentIntentId);
        payment.setCheckoutUrl("https://checkout.stripe.test/" + sessionId);
        payment.setAmount(2000L);
        payment.setCurrency("usd");
        payment.setCustomerEmail("user@test.com");
        payment.setStatus(status);
        return paymentRepository.save(payment);
    }

    private Payment awaitPayment(UUID orderId, PaymentStatus expected) {
        await().atMost(5, SECONDS).untilAsserted(() ->
                assertThat(paymentRepository.findByOrderId(orderId))
                        .hasValueSatisfying(p -> assertThat(p.getStatus()).isEqualTo(expected)));
        return paymentRepository.findByOrderId(orderId).orElseThrow();
    }

    /**
     * After payment service create the session it will publish session created event.
     * Order Service receives this event and here we just mimic the test is receiving the event.
     */
    private Message assertThatSessionCreatedEventReceived() {
        Message message = rabbitTemplate.receive(PAYMENT_EVENTS_QUEUE, 5000);
        assertThat(message).as("expected an event on the payment exchange").isNotNull();
        return message;
    }

    private Message assertThatPaymentSucceededEventReceived() {
        Message message = rabbitTemplate.receive(PAYMENT_EVENTS_QUEUE, 5000);
        assertThat(message).as("expected a payment succeeded event").isNotNull();
        return message;
    }

    private Message assertThatPaymentFailedReceived() {
        Message message = rabbitTemplate.receive(PAYMENT_EVENTS_QUEUE, 5000);
        assertThat(message).as("expected a payment failed event").isNotNull();
        return message;
    }

    private Message assertThatPaymentRefundedReceived() {
        Message message = rabbitTemplate.receive(PAYMENT_EVENTS_QUEUE, 5000);
        assertThat(message).as("expected a payment refunded event").isNotNull();
        return message;
    }

    /**
     * "Nothing happened" can only be checked by waiting briefly; 500 ms is plenty for a local broker.
     */
    private void assertNoMoreEvents() {
        assertThat(rabbitTemplate.receive(PAYMENT_EVENTS_QUEUE, 500)).as("no further event expected").isNull();
    }

    private String routingKey(Message message) {
        return message.getMessageProperties().getReceivedRoutingKey();
    }

    private String body(Message message) {
        return new String(message.getBody(), UTF_8);
    }

    private ResultActions postWebhook(String payload, String signatureHeader) throws Exception {
        return mockMvc.perform(post("/payments/webhook")
                .header("Stripe-Signature", signatureHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload));
    }

    /**
     * Minimal Stripe event; api_version matches the SDK so the controller can deserialize the session.
     */
    private String checkoutCompletedEvent(String sessionId, String paymentIntentId) {
        return """
                {
                  "id": "evt_test_%s",
                  "object": "event",
                  "api_version": "%s",
                  "created": %d,
                  "livemode": false,
                  "type": "checkout.session.completed",
                  "data": {
                    "object": {
                      "id": "%s",
                      "object": "checkout.session",
                      "payment_status": "paid",
                      "payment_intent": "%s"
                    }
                  }
                }
                """.formatted(UUID.randomUUID(), Stripe.API_VERSION, Instant.now().getEpochSecond(),
                sessionId, paymentIntentId);
    }

    /**
     * Stripe's scheme: header "t=<unix time>,v1=<hex HMAC-SHA256 of '<t>.<payload>' keyed with the webhook secret>".
     */
    private String signatureHeader(String payload) throws Exception {
        long timestamp = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(UTF_8), "HmacSHA256"));
        String signature = HexFormat.of().formatHex(mac.doFinal((timestamp + "." + payload).getBytes(UTF_8)));
        return "t=" + timestamp + ",v1=" + signature;
    }
}