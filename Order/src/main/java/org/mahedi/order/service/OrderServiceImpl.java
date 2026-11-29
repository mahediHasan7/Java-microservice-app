package org.mahedi.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.order.client.ProductServiceClient;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.dto.CustomerIdentity;
import org.mahedi.order.dto.OrderCreateDto;
import org.mahedi.order.dto.OrderResponseDto;
import org.mahedi.order.dto.ProductResponse;
import org.mahedi.order.entity.Order;
import org.mahedi.order.entity.OrderItem;
import org.mahedi.order.entity.ShippingAddress;
import org.mahedi.order.enums.OrderStatus;
import org.mahedi.order.event.NotificationEvents;
import org.mahedi.order.event.OrderEvents.OrderCreatedEvent;
import org.mahedi.order.event.OrderEvents.OrderItemEvent;
import org.mahedi.order.event.OrderEvents.StockAdjustmentEvent;
import org.mahedi.order.event.PaymentEvents.PaymentRequestedEvent;
import org.mahedi.order.mapper.OrderMapper;
import org.mahedi.order.messaging.publisher.OrderEventPublisher;
import org.mahedi.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final ProductServiceClient productServiceClient;
    private final OrderEventPublisher orderEventPublisher;


    @Override
    @Transactional
    public OrderResponseDto createOrder(OrderCreateDto order, CustomerIdentity customerIdentity) {
        Order orderEntity = new Order();
        orderEntity.setStatus(OrderStatus.PENDING);

        // validate products and calculate total amount
        Map<UUID, ProductResponse> products = new HashMap<>();
        long total = 0L;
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

        // set customer identity
        orderEntity.setUserId(customerIdentity.userId());
        orderEntity.setUserEmail(customerIdentity.email());
        orderEntity.setUserName(customerIdentity.name());

        Order savedOrder = orderRepository.save(orderEntity);

        // Sending order created event to Order exchange
        List<OrderItemEvent> items = savedOrder.getOrderItems()
                .stream()
                .map(item -> new OrderItemEvent(
                        item.getProductId(),
                        item.getQuantity()
                ))
                .toList();

        log.info("Order created: {}", savedOrder.getId());

        OrderCreatedEvent orderCreatedEvent = new OrderCreatedEvent(savedOrder.getId(), items);

        orderEventPublisher.publish(RabbitMQConfig.ORDER_CREATED_ROUTING_KEY, orderCreatedEvent);

        return orderMapper.toResponseDto(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponseDto getOrderById(UUID id) {
        Order order = orderRepository.findById(id).orElseThrow();
        return orderMapper.toResponseDto(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponseDto> getOrderByUserId(Long userId) {
        List<Order> orders = orderRepository.getOrdersByUserId(userId);
        return orders.stream().map(orderMapper::toResponseDto).toList();
    }

    @Transactional
    public void processPaymentRefunded(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Order not found: " + orderId));

        // RabbitMQ is at-least-once: ignore duplicates so stock isn't released twice
        if (order.getStatus() == OrderStatus.REFUNDED) {
            return;
        }

        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);

        // Publish StockAdjustmentEvent to product exchange to release stock
        List<OrderItemEvent> items = order.getOrderItems()
                .stream()
                .map(item -> new OrderItemEvent(
                        item.getProductId(),
                        item.getQuantity()
                ))
                .toList();

        StockAdjustmentEvent stockAdjustmentEvent = new StockAdjustmentEvent(order.getId(), items);

        orderEventPublisher.publish(RabbitMQConfig.STOCK_ADJUSTMENT_ROUTING_KEY, stockAdjustmentEvent);

        // Publish order canceled notification to Order Exchange
        NotificationEvents.OrderCancelledNotificationEvent notificationEvent = new NotificationEvents.OrderCancelledNotificationEvent(
                order.getId(),
                order.getUserName(),
                order.getUserEmail(),
                order.getTotalAmount()
        );
        orderEventPublisher.publish(RabbitMQConfig.ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY, notificationEvent);
    }

    @Override
    @Transactional
    public void processStockReservationResult(UUID orderId, boolean success) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        if (success) {
            order.setStatus(OrderStatus.STOCK_RESERVED);
            orderRepository.save(order);

            // Send PaymentRequestedEvent to order exchange
            PaymentRequestedEvent paymentRequestedEvent = new PaymentRequestedEvent(order.getId(), order.getTotalAmount(), "usd", order.getUserEmail());

            orderEventPublisher.publish(RabbitMQConfig.PAYMENT_REQUESTED_ROUTING_KEY, paymentRequestedEvent);

        } else {
            order.setStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
        }
    }

    @Override
    @Transactional
    public void processPaymentSessionCreated(UUID orderId, String checkoutUrl) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.setCheckoutUrl(checkoutUrl);
        order.setStatus(OrderStatus.PAYMENT_PENDING);
        orderRepository.save(order);
    }

    @Override
    @Transactional
    public void processPaymentSucceeded(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.setStatus(OrderStatus.PAID);
        orderRepository.save(order);

        // Publish order confirmed notification to Order Exchange
        NotificationEvents.OrderConfirmedNotificationEvent notificationEvent = new NotificationEvents.OrderConfirmedNotificationEvent(
                order.getId(),
                order.getUserName(),
                order.getUserEmail(),
                order.getTotalAmount()
        );
        orderEventPublisher.publish(RabbitMQConfig.ORDER_CONFIRMED_NOTIFICATION_ROUTING_KEY, notificationEvent);
    }

    @Override
    @Transactional
    public void processPaymentFailed(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.setStatus(OrderStatus.PAYMENT_FAILED);
        orderRepository.save(order);

        // Publish order canceled notification to Order Exchange
        NotificationEvents.OrderCancelledNotificationEvent notificationEvent = new NotificationEvents.OrderCancelledNotificationEvent(
                order.getId(),
                order.getUserName(),
                order.getUserEmail(),
                order.getTotalAmount()
        );
        orderEventPublisher.publish(RabbitMQConfig.ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY, notificationEvent);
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

