package org.mahedi.notification.service;


import org.mahedi.notification.event.NotificationEvents.OrderConfirmedNotificationEvent;
import org.mahedi.notification.event.NotificationEvents.OrderCancelledNotificationEvent;

public interface NotificationService {

    public void sendOrderConfirmedNotification(OrderConfirmedNotificationEvent event);
    public void sendOrderCancelledNotification(OrderCancelledNotificationEvent event);
}
