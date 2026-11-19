package org.mahedi.product.messaging;

import lombok.RequiredArgsConstructor;
import org.mahedi.product.config.RabbitMQConfig;
import org.mahedi.product.event.OrderCreatedEvent;
import org.mahedi.product.event.OrderItemEvent;
import org.mahedi.product.event.StockResultEvent;
import org.mahedi.product.service.ProductService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class OrderCreatedListener {
    private final ProductService productService;
    private final RabbitTemplate rabbitTemplate;

    @RabbitListener( queues = RabbitMQConfig.ORDER_CREATED_QUEUE )
    public void handleOrderCreated(OrderCreatedEvent event) {

        List<OrderItemEvent> orderedItems = event.getItems();

        boolean success = productService.reserveStock(orderedItems);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EXCHANGE,
                RabbitMQConfig.STOCK_RESULT_ROUTING_KEY,
                new StockResultEvent( event.getOrderId(), success )
        );
    }
}
