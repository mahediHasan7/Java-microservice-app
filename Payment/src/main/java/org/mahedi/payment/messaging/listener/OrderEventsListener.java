package org.mahedi.payment.messaging.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.payment.event.PaymentEvents.OrderCreatedEvent;
import org.mahedi.payment.config.RabbitMQConfig;
import org.mahedi.payment.service.PaymentService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventsListener {

    private final PaymentService paymentService;

    @RabbitListener(queues = RabbitMQConfig.ORDER_CREATED_QUEUE)
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("Received order.created for order {}", event.orderId());
        paymentService.initiatePayment(event);
    }
}