package org.mahedi.payment.service;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OrderWorkflowService {

    private final RabbitTemplate rabbitTemplate;

//    public void requestPayment(Order order) {
//
//        PaymentRequestEvent event =
//                new PaymentRequestEvent(
//                        order.getId(),
//                        order.getUserId(),
//                        order.getTotalAmount());
//
//        rabbitTemplate.convertAndSend(
//                PAYMENT_EXCHANGE,
//                PAYMENT_ROUTING_KEY,
//                event);
//    }
}