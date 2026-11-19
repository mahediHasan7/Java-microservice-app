package org.mahedi.order.messaging.publisher;

import lombok.RequiredArgsConstructor;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.entity.Order;
import org.mahedi.order.event.OrderCreatedEvent;
import org.mahedi.order.event.OrderItemEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class OrderEventPublisher {
    private final RabbitTemplate rabbitTemplate;

    // Publish Order Created Event
    public void sendOrderCreatedEvent(Order order) {
        List<OrderItemEvent> items = order.getOrderItems()
                .stream()
                .map(item -> new OrderItemEvent(
                        item.getProductId(),
                        item.getQuantity()
                ))
                .toList();

        OrderCreatedEvent orderCreatedEvent = new OrderCreatedEvent( order.getId(), items );

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                orderCreatedEvent
        );
    }
}
