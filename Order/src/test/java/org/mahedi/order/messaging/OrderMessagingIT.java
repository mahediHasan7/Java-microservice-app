package org.mahedi.order.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.messaging.listener.PaymentEventListener;
import org.mahedi.order.messaging.listener.ProductEventListener;
import org.mahedi.order.service.OrderService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.amqp.autoconfigure.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.util.Map;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;


/**
 * Real RabbitMQ, no database: loads only the Rabbit config and the two listeners,
 * with OrderService mocked. Verifies routing, JSON conversion and dead-lettering.
 */
@SpringBootTest(classes = {
        RabbitMQConfig.class,
        PaymentEventListener.class,
        ProductEventListener.class,
        OrderMessagingIT.TestBeans.class
})
@ImportAutoConfiguration(RabbitAutoConfiguration.class)
@Testcontainers
class OrderMessagingIT {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    RabbitTemplate rabbitTemplate;

    @MockitoBean
    OrderService orderService;

    // real methods run compare to @MockBean, which does not run real methods. And also we can use verify() to check if the real methods are called or not. This is useful for testing the listener methods.
    @MockitoSpyBean
    private PaymentEventListener paymentEventListener;

    @Test
    void paymentSucceededEvent_isRoutedToOrderService() {
        UUID orderId = UUID.randomUUID();

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.PAYMENT_EXCHANGE,
                RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY,
                Map.of("orderId", orderId.toString()));

        verify(orderService, timeout(5000)).processPaymentSucceeded(orderId);
    }

    // deserialize the event payload from byte array to Java objects and route to OrderService
    @Test
    void stockResultEvent_isDeserializedAndRoutedToOrderService() {
        UUID orderId = UUID.randomUUID();

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.PRODUCT_EXCHANGE,
                RabbitMQConfig.STOCK_RESULT_ROUTING_KEY,
                Map.of("orderId", orderId.toString(), "success", true));

        verify(orderService, timeout(5000)).processStockReservationResult(orderId, true);
    }

    /**
     * Requires factory.setDefaultRequeueRejected(false) in RabbitMQConfig.
     * Without it the poison message is requeued forever and never reaches the DLQ.
     * But for this specific test, Spring rejects it during JSON conversion, before the PaymentEventListener runs. That fatal conversion error is rejected even with the default requeue setting true. we do not need to set it to false for this test to pass.
     */
    @Test
    void malformedPaymentEvent_isDeadLetteredAndNeverReachesOrderService() {
        rabbitTemplate.send(
                RabbitMQConfig.PAYMENT_EXCHANGE,
                RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY,
                new Message("not-json".getBytes(UTF_8))); // sending a non-JSON string to byte[] message body, which will cause fatal conversion error before the PaymentEventListener runs, and the message will be rejected and dead-lettered

        Message deadLettered = rabbitTemplate.receive(RabbitMQConfig.PAYMENT_EVENTS_QUEUE + ".dlq", 5000);

        assertThat(deadLettered).isNotNull();
        verifyNoInteractions(orderService);
        verifyNoInteractions(paymentEventListener);
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }
}