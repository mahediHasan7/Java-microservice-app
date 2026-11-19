package org.mahedi.order.service;

import lombok.RequiredArgsConstructor;
import org.mahedi.order.client.ProductServiceClient;
import org.mahedi.order.dto.*;
import org.mahedi.order.entity.Order;
import org.mahedi.order.entity.OrderItem;
import org.mahedi.order.entity.ShippingAddress;
import org.mahedi.order.enums.OrderStatus;
import org.mahedi.order.mapper.OrderMapper;
import org.mahedi.order.messaging.publisher.OrderEventPublisher;
import org.mahedi.order.repository.OrderRepository;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final ProductServiceClient productServiceClient;
    private final OrderEventPublisher orderEventPublisher;


    @Override
    public OrderResponseDto createOrder(OrderCreateDto order) {
        Order orderEntity = new Order();
        orderEntity.setUserId(order.getUserId());
        orderEntity.setStatus(OrderStatus.PENDING);

        // validate products and calculate total amount
        Map<UUID, ProductResponse> products = new HashMap<>();
        double total = 0;
        for (var item : order.getOrderItems()) {

            ProductResponse product = productServiceClient.getProductById(item.getProductId());
            products.put(item.getProductId(), product);

            if (product.getStock() < item.getQuantity()) {
                throw new RuntimeException("Product: " + product.getName() + " has insufficient stock. " + "Available: " + product.getStock() + ". " + "Requested: " + item.getQuantity() + ". " + "id: " + product.getId());
            }

            total += product.getPrice() * item.getQuantity();
        }

        orderEntity.setTotalAmount(total);
        orderEntity.setCreatedAt(java.time.LocalDateTime.now());

        // create and set shipping address
        orderEntity.setShippingAddress(createShippingAddress(order));

        // create and set orderItems
        List<OrderItem> orderItems = createOrderItems(order, orderEntity, products);
        orderEntity.setOrderItems(orderItems);

        Order savedOrder = orderRepository.save(orderEntity);

        // Sending order created event to rabbitmq
        orderEventPublisher.sendOrderCreatedEvent(savedOrder);

        return orderMapper.toResponseDto(savedOrder);
    }

    @Override
    public OrderResponseDto getOrderById(UUID id) {
        Order order = orderRepository.findById(id).orElseThrow();
        return orderMapper.toResponseDto(order);
    }

    @Override
    public List<OrderResponseDto> getOrderByUserId(Long userId) {
       List<Order> orders = orderRepository.getOrdersByUserId(userId);
       return orders.stream().map(orderMapper::toResponseDto).toList();
    }

    private ShippingAddress createShippingAddress(OrderCreateDto dto) {

        return orderMapper.toShippingAddressEntity(dto.getShippingAddress());
    }

    private List<OrderItem> createOrderItems(
            OrderCreateDto dto,
            Order orderEntity,
            Map<UUID, ProductResponse> products) {

        List<OrderItem> orderItems = new ArrayList<>();
        for (var item : dto.getOrderItems()) {
            ProductResponse product = products.get(item.getProductId());

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(orderEntity);  // each order item is associated with the order entity
            orderItem.setProductId(item.getProductId());
            orderItem.setSku(product.getSku());
            orderItem.setQuantity(item.getQuantity());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setSubtotal(product.getPrice() * item.getQuantity());

            orderItems.add(orderItem);
        }
        return orderItems;
    }

}

