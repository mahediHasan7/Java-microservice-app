package org.mahedi.notification.messaging.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.notification.config.RabbitMQConfig;
import org.mahedi.notification.event.NotificationEvents.OrderConfirmedNotificationEvent;
import org.mahedi.notification.event.NotificationEvents.OrderCancelledNotificationEvent;
import org.mahedi.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventsListener {
    private final NotificationService notificationService;

    @RabbitListener( queues = RabbitMQConfig.NOTIFICATION_QUEUE )
    public void onOrderConfirmed(OrderConfirmedNotificationEvent event) {
        log.info("Received Order Confirmed Event: {}", event);
        notificationService.sendOrderConfirmedNotification(event);
    }

    @RabbitListener( queues = RabbitMQConfig.NOTIFICATION_QUEUE )
    public void onOrderCancelled(OrderCancelledNotificationEvent event) {
        log.info("Received Order Cancelled Event: {}", event);
        notificationService.sendOrderCancelledNotification(event);
    }

}
