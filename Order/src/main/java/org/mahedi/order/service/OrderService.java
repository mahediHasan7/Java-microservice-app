package org.mahedi.order.service;


import org.mahedi.order.dto.CustomerIdentity;
import org.mahedi.order.dto.OrderCreateDto;
import org.mahedi.order.dto.OrderResponseDto;

import java.util.List;
import java.util.UUID;

public interface OrderService {
    OrderResponseDto createOrder(OrderCreateDto order, CustomerIdentity customerIdentity);
    OrderResponseDto getOrderById(UUID id);
    List<OrderResponseDto> getOrderByUserId(Long userId);
    void processStockReservationResult(UUID orderId, boolean success);
    void processPaymentSessionCreated(UUID orderId, String checkoutUrl);
    void processPaymentSucceeded(UUID orderId);
    void processPaymentFailed(UUID orderId);
    void processPaymentRefunded(UUID orderId);
}
