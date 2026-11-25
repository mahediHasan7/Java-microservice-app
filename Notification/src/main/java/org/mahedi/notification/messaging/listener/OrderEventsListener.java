package org.mahedi.notification.messaging.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.notification.config.RabbitMQConfig;
import org.mahedi.notification.event.NotificationEvents.OrderConfirmedNotificationEvent;
import org.mahedi.notification.event.NotificationEvents.OrderCancelledNotificationEvent;
import org.mahedi.notification.service.NotificationService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventsListener {
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @RabbitListener( queues = RabbitMQConfig.NOTIFICATION_QUEUE )
    public void onOrderConfirmed(Message message) {

        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        if (routingKey.equals(RabbitMQConfig.ORDER_CONFIRMED_NOTIFICATION_ROUTING_KEY))
        {
            try {
                OrderConfirmedNotificationEvent event = objectMapper.readValue(message.getBody(), OrderConfirmedNotificationEvent.class);
                log.info("RECEIVED EVENT; {}", event);
                notificationService.sendOrderConfirmedNotification(event);
            } catch (Exception e) {
                log.error("Error processing Order Confirmed Event", e);
            }
        } else if (routingKey.equals(RabbitMQConfig.ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY)) {
            try {
                OrderCancelledNotificationEvent event = objectMapper.readValue(message.getBody(), OrderCancelledNotificationEvent.class);
                log.info("RECEIVED EVENT; {}", event);
                notificationService.sendOrderCancelledNotification(event);
            } catch (Exception e) {
                log.error("Error processing Order Cancelled Event", e);
            }
        } else {
            log.warn("Received unknown routing key: {}", routingKey);
        }
    }

}
