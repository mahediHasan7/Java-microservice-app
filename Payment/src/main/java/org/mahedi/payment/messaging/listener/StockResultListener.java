package org.mahedi.payment.messaging.listener;

import lombok.RequiredArgsConstructor;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StockResultListener {

//    private final OrderRepository orderRepository;
//
//    @RabbitListener( queues = RabbitMQConfig.STOCK_RESULT_QUEUE )
//    public void handleStockResult( StockResultEvent event ) {
//
//        Order order = orderRepository.findById( event.getOrderId() ).orElseThrow();
//
//        if (event.isSuccess()) {
//            order.setStatus(OrderStatus.STOCK_RESERVED);
//            orderRepository.save(order);
//
//            // Send message to payment service to request payment
//
//        } else {
//            order.setStatus(OrderStatus.CANCELLED);
//            orderRepository.save(order);
//        }
//
//    }
}