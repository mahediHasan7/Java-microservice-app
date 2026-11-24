package org.mahedi.order.messaging.listener;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.service.OrderService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventListener {

    private final ObjectMapper objectMapper;
    private final OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_EVENTS_QUEUE)
    public void handlePaymentEvent( @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey, Message message) {

        /*
           message datatype is byte[], which contains JSON representation of the event.
           We need to deserialize it into Java objects. Here, we used Map<String, Object> to represent the event payload
        */
        Map<String, Object> event;
        byte[] body = message.getBody(); // this byte array contains the JSON representation of the event
        try {
            event = objectMapper.readValue(body, new TypeReference<>() {});
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid payment event payload", ex);
        }

        switch (routingKey) {
            case RabbitMQConfig.PAYMENT_SESSION_CREATED_ROUTING_KEY ->
                    handleSessionCreated(event);
            case RabbitMQConfig.PAYMENT_SUCCEEDED_ROUTING_KEY ->
                    handlePaymentSucceeded(event);
            case RabbitMQConfig.PAYMENT_FAILED_ROUTING_KEY ->
                    handlePaymentFailed(event);
            case RabbitMQConfig.PAYMENT_REFUNDED_ROUTING_KEY ->
                    handlePaymentRefunded(event);
            default ->
                    throw new IllegalArgumentException("Unknown payment routing key: " + routingKey);
        }
    }

    private void handleSessionCreated(Map<String, Object> payload) {
        log.info("RECEIVED EVENT {}", payload);
        UUID orderId = extractOrderId(payload);
        String checkoutUrl = (String) payload.get("checkoutUrl");
        orderService.processPaymentSessionCreated(orderId, checkoutUrl);
    }

    private void handlePaymentSucceeded(Map<String, Object> payload) {
        log.info("RECEIVED EVENT {}", payload);
        UUID orderId = extractOrderId(payload);
        orderService.processPaymentSucceeded(orderId);
    }

    private void handlePaymentFailed(Map<String, Object> payload) {
        log.info("RECEIVED EVENT {}", payload);
        UUID orderId = extractOrderId(payload);
        orderService.processPaymentFailed(orderId);
    }

    private void handlePaymentRefunded(Map<String, Object> payload) {
        log.info("RECEIVED EVENT {}", payload);
        UUID orderId= extractOrderId(payload);
        orderService.processPaymentRefunded(orderId);
    }

    private UUID extractOrderId(Map<String, Object> payload) {
        Object orderIdValue = payload.get("orderId");
        if (orderIdValue instanceof UUID) {
            return (UUID) orderIdValue;
        } else if (orderIdValue instanceof String) {
            return UUID.fromString((String) orderIdValue);
        } else {
            throw new IllegalArgumentException("Invalid orderId type in payload: " + orderIdValue);
        }
    }
}
