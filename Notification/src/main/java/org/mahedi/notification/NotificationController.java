package org.mahedi.notification;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.mahedi.notification.event.NotificationEvents.OrderCancelledNotificationEvent;
import org.mahedi.notification.event.NotificationEvents.OrderConfirmedNotificationEvent;
import org.mahedi.notification.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    // POST /notifications/confirmed
    @PostMapping("/confirmed")
    public ResponseEntity<String> sendOrderConfirmedNotification(@Valid @RequestBody OrderConfirmedNotificationEvent orderDetails) {
        notificationService.sendOrderConfirmedNotification(orderDetails);
        return ResponseEntity.ok("Order confirmed notification sent successfully.");
    }

    // POST /notifications/cancelled
    @PostMapping("/cancelled")
    public ResponseEntity<String> sendOrderCancelledNotification(@Valid @RequestBody OrderCancelledNotificationEvent orderDetails) {
        notificationService.sendOrderCancelledNotification(orderDetails);
        return ResponseEntity.ok("Order cancelled notification sent successfully.");
    }

}
