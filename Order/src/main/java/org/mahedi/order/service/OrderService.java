package org.mahedi.order.service;


import org.mahedi.order.dto.OrderCreateDto;
import org.mahedi.order.dto.OrderResponseDto;

import java.util.List;
import java.util.UUID;

public interface OrderService {
    OrderResponseDto createOrder(OrderCreateDto order);
    OrderResponseDto getOrderById(UUID id);
    List<OrderResponseDto> getOrderByUserId(Long userId);
}
