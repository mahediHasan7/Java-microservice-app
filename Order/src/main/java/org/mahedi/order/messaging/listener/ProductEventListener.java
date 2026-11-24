package org.mahedi.order.messaging.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.event.OrderEvents.StockResultEvent;
import org.mahedi.order.service.OrderService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
@Slf4j
public class ProductEventListener {

    private final OrderService orderService;

    @RabbitListener( queues = RabbitMQConfig.STOCK_RESULT_QUEUE )
    public void handleStockResult( StockResultEvent event ) {
        log.info("RECEIVED EVENT {}", event);
        orderService.processStockReservationResult(event.orderId(), event.success());
    }
}