package org.mahedi.product.messaging.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.product.config.RabbitMQConfig;
import org.mahedi.product.event.ProductEvents.StockAdjustmentEvent;
import org.mahedi.product.event.ProductEvents.OrderItemEvent;
import org.mahedi.product.event.ProductEvents.OrderCreatedEvent;
import org.mahedi.product.service.ProductService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventsListener {
    private final ProductService productService;

    @RabbitListener( queues = RabbitMQConfig.ORDER_CREATED_QUEUE )
    public void handleOrderCreated(OrderCreatedEvent event) {
        log.info("RECEIVED EVENT {}", event);
        UUID orderId = event.orderId();
        List<OrderItemEvent> orderedItems = event.items();

        productService.reserveStock(orderId, orderedItems);
    }

    @RabbitListener( queues = RabbitMQConfig.STOCK_ADJUSTMENT_QUEUE )
    public void handleStockAdjustment(StockAdjustmentEvent event) {
        log.info("RECEIVED EVENT {}", event);
        productService.adjustStock(event.items());
    }
}
