package org.mahedi.order.messaging.listener;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.service.OrderService;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PaymentEventListenerTest {

    private static final UUID ORDER_ID = UUID.randomUUID();

    @Mock
    OrderService orderService;

    PaymentEventListener listener;

    @BeforeEach
    void setUp() {
        // real ObjectMapper: we want to test real JSON parsing, only OrderService is mocked
        listener = new PaymentEventListener(new ObjectMapper(), orderService);
    }

    @Test
    void sessionCreated_routesToProcessPaymentSessionCreated() {
        listener.handlePaymentEvent(
                RabbitMQConfig.PAYMENT_SESSION_CREATED_ROUTING_KEY,
                message("""
                        {"orderId":"%s","checkoutUrl":"https://checkout.test/abc"}
                        """.formatted(ORDER_ID)));

        verify(orderService).processPaymentSessionCreated(ORDER_ID, "https://checkout.test/abc");
    }

    @Test
    void paymentSucceeded_routesToProcessPaymentSucceeded() {
        listener.handlePaymentEvent(
                RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY, orderIdMessage());

        verify(orderService).processPaymentSucceeded(ORDER_ID);
    }

    @Test
    void paymentFailed_routesToProcessPaymentFailed() {
        listener.handlePaymentEvent(
                RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY, orderIdMessage());

        verify(orderService).processPaymentFailed(ORDER_ID);
    }

    @Test
    void paymentRefunded_routesToProcessPaymentRefunded() {
        listener.handlePaymentEvent(
                RabbitMQConfig.PAYMENT_REFUNDED_ROUTING_KEY, orderIdMessage());

        verify(orderService).processPaymentRefunded(ORDER_ID);
    }

    @Test
    void unknownRoutingKey_throwsAndDoesNotTouchOrderService() {
        assertThatThrownBy(() -> listener.handlePaymentEvent("payment.unknown", orderIdMessage()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown payment routing key");

        verifyNoInteractions(orderService);
    }

    @Test
    void malformedJson_throwsAndDoesNotTouchOrderService() {
        assertThatThrownBy(() -> listener.handlePaymentEvent(
                RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY, message("not-json")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid payment event payload");

        verifyNoInteractions(orderService);
    }

    // ---------- helpers ----------

    private Message orderIdMessage() {
        return message("{\"orderId\":\"" + ORDER_ID + "\"}");
    }

    private Message message(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8));
    }
}