package org.mahedi.order.service;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mahedi.order.client.ProductServiceClient;
import org.mahedi.order.config.RabbitMQConfig;
import org.mahedi.order.dto.CustomerIdentity;
import org.mahedi.order.dto.OrderCreateDto;
import org.mahedi.order.dto.OrderItemDto;
import org.mahedi.order.dto.ProductResponse;
import org.mahedi.order.entity.Order;
import org.mahedi.order.entity.OrderItem;
import org.mahedi.order.enums.OrderStatus;
import org.mahedi.order.event.NotificationEvents.OrderCancelledNotificationEvent;
import org.mahedi.order.event.NotificationEvents.OrderConfirmedNotificationEvent;
import org.mahedi.order.event.OrderEvents.OrderCreatedEvent;
import org.mahedi.order.event.OrderEvents.StockAdjustmentEvent;
import org.mahedi.order.event.PaymentEvents.PaymentRequestedEvent;
import org.mahedi.order.mapper.OrderMapper;
import org.mahedi.order.messaging.publisher.OrderEventPublisher;
import org.mahedi.order.repository.OrderRepository;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link OrderServiceImpl}.
 * <p>
 * We are testing the service's business logic, while mocking the repository, mapper, and event publisher to verify that the correct methods are called with the expected parameters.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();

    @Mock
    OrderRepository orderRepository;
    @Mock
    OrderMapper orderMapper;
    @Mock
    ProductServiceClient productServiceClient;
    @Mock
    OrderEventPublisher orderEventPublisher;

    @InjectMocks
    OrderServiceImpl service;

    // ---------- createOrder ----------
    @Test
    void createOrder_validRequest_savesPendingOrderAndPublishesOrderCreatedEvent() {
        when(productServiceClient.getProductById(PRODUCT_ID)).thenReturn(product(10));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(ORDER_ID);
            return o;
        });

        service.createOrder(orderRequest(2), new CustomerIdentity(1L, "user@test.com", "Test User"));

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(ORDER_ID);
        assertThat(saved.getValue().getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(saved.getValue().getTotalAmount()).isEqualTo(2000L); // 1000 x 2

        verify(orderEventPublisher).publish(
                eq(RabbitMQConfig.ORDER_CREATED_ROUTING_KEY), any(OrderCreatedEvent.class));
    }

    @Test
    void createOrder_insufficientStock_throwsAndSavesNothing() {
        when(productServiceClient.getProductById(PRODUCT_ID)).thenReturn(product(1));

        // Product has only 1 in stock, but the order requests 5, so it should throw an exception
        assertThatThrownBy(() ->
                service.createOrder(orderRequest(5), new CustomerIdentity(1L, "user@test.com", "Test User")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("insufficient stock");


        // verify that nothing was saved and no events were published
        verifyNoInteractions(orderRepository, orderEventPublisher);
    }

    // ---------- stock reservation result ----------

    @Test
    void processStockReservationResult_success_marksStockReservedAndRequestsPayment() {
        Order order = order(OrderStatus.PENDING);
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

        service.processStockReservationResult(ORDER_ID, true);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.STOCK_RESERVED);
        verify(orderEventPublisher).publish(
                eq(RabbitMQConfig.PAYMENT_REQUESTED_ROUTING_KEY), any(PaymentRequestedEvent.class));
    }

    @Test
    void processStockReservationResult_failure_cancelsOrderWithoutRequestingPayment() {
        Order order = order(OrderStatus.PENDING);
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

        service.processStockReservationResult(ORDER_ID, false);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verifyNoInteractions(orderEventPublisher);
    }


    // ---------- payment session created ----------

    @Test
    void processPaymentSessionCreated_whenOrderExists_thenSetsCheckoutUrlAndMarksPaymentPending() {
        String checkoutUrl = "https://checkout.stripe.com/test-session";
        Order order = order(OrderStatus.STOCK_RESERVED);

        when(orderRepository.findById(ORDER_ID))
                .thenReturn(Optional.of(order));

        service.processPaymentSessionCreated(ORDER_ID, checkoutUrl);

        assertThat(order.getCheckoutUrl()).isEqualTo(checkoutUrl);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);

        verify(orderRepository).save(order);
    }

    // ---------- payment results ----------

    @Test
    void processPaymentSucceeded_whenOrderExists_thenMarksOrderAsPaidAndPublishesConfirmationNotification() {
        Order order = order(OrderStatus.PAYMENT_PENDING);

        when(orderRepository.findById(ORDER_ID))
                .thenReturn(Optional.of(order));

        service.processPaymentSucceeded(ORDER_ID);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);

        verify(orderRepository).save(order);

        verify(orderEventPublisher).publish(
                eq(RabbitMQConfig.ORDER_CONFIRMED_NOTIFICATION_ROUTING_KEY),
                any(OrderConfirmedNotificationEvent.class)
        );
    }

    @Test
    void processPaymentFailed_whenProcessPaymentFailed_thenMarksOrderAsPaymentFailedAndPublishesCancellationNotification() {
        Order order = order(OrderStatus.PAYMENT_PENDING);
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

        service.processPaymentFailed(ORDER_ID);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        verify(orderEventPublisher).publish(
                eq(RabbitMQConfig.ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY),
                any(OrderCancelledNotificationEvent.class));
    }

    // ---------- refund (idempotency) ----------

    @Test
    void processPaymentRefunded_givenPaidOrder_shouldRefundAndPublishEvents() {
        Order order = order(OrderStatus.PAID);
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

        service.processPaymentRefunded(ORDER_ID);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        verify(orderEventPublisher).publish(
                eq(RabbitMQConfig.STOCK_ADJUSTMENT_ROUTING_KEY), any(StockAdjustmentEvent.class));
        verify(orderEventPublisher).publish(
                eq(RabbitMQConfig.ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY),
                any(OrderCancelledNotificationEvent.class));
    }

    @Test
    void processPaymentRefunded_givenRefundedOrder_shouldIgnoreDuplicateMessage() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.REFUNDED)));

        service.processPaymentRefunded(ORDER_ID);

        verify(orderRepository, never()).save(any());
        verifyNoInteractions(orderEventPublisher);
    }

    // ---------- test data helpers ----------

    private ProductResponse product(int stock) {
        ProductResponse p = new ProductResponse();
        p.setId(PRODUCT_ID);
        p.setName("Keyboard");
        p.setSku("KB-001");
        p.setPrice(1000L);
        p.setStock(stock);
        return p;
    }

    private OrderCreateDto orderRequest(int quantity) {
        OrderItemDto item1 = new OrderItemDto();
        item1.setProductId(PRODUCT_ID);
        item1.setQuantity(quantity);

        OrderCreateDto dto = new OrderCreateDto();
        dto.setOrderItems(List.of(item1));
        return dto;
    }

    private Order order(OrderStatus status) {
        OrderItem item = new OrderItem();
        item.setProductId(PRODUCT_ID);
        item.setQuantity(2);

        Order order = new Order();
        order.setId(ORDER_ID);
        order.setStatus(status);
        order.setTotalAmount(2000L);
        order.setUserName("Test User");
        order.setUserEmail("user@test.com");
        order.setOrderItems(List.of(item));
        return order;
    }
}