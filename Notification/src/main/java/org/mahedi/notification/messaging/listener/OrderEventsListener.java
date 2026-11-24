package org.mahedi.notification.messaging.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.notification.config.RabbitMQConfig;
import org.mahedi.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventsListener {
    private final NotificationService notificationService;

    @RabbitListener( queues = RabbitMQConfig.NOTIFICATION_QUEUE )
    public void handleOrderCreatedEvent(String orderId) {
        log.info("Received order created event for orderId: {}", orderId);
    }



}
