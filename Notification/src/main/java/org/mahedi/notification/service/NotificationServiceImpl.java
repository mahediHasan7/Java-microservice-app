package org.mahedi.notification.service;


import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import org.mahedi.notification.event.NotificationEvents;
import org.mahedi.notification.event.NotificationEvents.OrderConfirmedNotificationEvent;
import org.mahedi.notification.event.NotificationEvents.OrderCancelledNotificationEvent;
import org.mahedi.notification.template.EmailTemplate;
import org.mahedi.notification.template.OrderCancelledTemplate;
import org.mahedi.notification.template.OrderConfirmedTemplate;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.resend.*;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final Resend resend = new Resend(System.getenv("RESEND_API_KEY"));

    @Override
    public void sendOrderConfirmedNotification(OrderConfirmedNotificationEvent event) {

        EmailTemplate orderConfirmedTemplate = new OrderConfirmedTemplate(event.customerName(), event.orderId(), event.totalAmount());

        sendEmail(orderConfirmedTemplate, event.userEmail());

    }

    @Override
    public void sendOrderCancelledNotification(OrderCancelledNotificationEvent event) {

        EmailTemplate orderCancelledTemplate = new OrderCancelledTemplate(event.customerName(), event.orderId());

        sendEmail(orderCancelledTemplate, event.userEmail());
    }

    private void sendEmail(EmailTemplate orderCancelledTemplate, String userEmail) {
        CreateEmailOptions params = CreateEmailOptions.builder()
                .from("Mahedi's Store <onboarding@resend.dev>")
                .to(userEmail)
                .subject(orderCancelledTemplate.getSubject())
                .html(orderCancelledTemplate.getHtml())
                .build();

        try {
            CreateEmailResponse data = resend.emails().send(params);
            System.out.println(data.getId());
        } catch (ResendException e) {
            e.printStackTrace();
        }
    }
}

