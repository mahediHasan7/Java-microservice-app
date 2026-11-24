package org.mahedi.notification.event;


import java.util.UUID;

public final class NotificationEvents {
    private NotificationEvents() {
    }

    public record OrderConfirmedNotificationEvent(UUID orderId, String customerName, String userEmail, Long totalAmount) { }
    public record OrderCancelledNotificationEvent(UUID orderId, String customerName, String userEmail, Long totalAmount) { }
}


// json body for OrderConfirmedNotificationEvent
/*
{
  "orderId": "123e4567-e89b-12d3-a456-426614174000",
  "customerName": "John Doe",
  "userEmail": "banglaud@gmail.com",
  "totalAmount": 100
 }
 */