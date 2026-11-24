package org.mahedi.order.event;

import java.util.UUID;

public final class NotificationEvents {
    private NotificationEvents() {
    }

    public record OrderConfirmedNotificationEvent(UUID orderId, String customerName, String userEmail, Long totalAmount) { }
    public record OrderCancelledNotificationEvent(UUID orderId, String customerName, String userEmail, Long totalAmount) { }
}
