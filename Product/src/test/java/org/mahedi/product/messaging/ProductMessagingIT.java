package org.mahedi.product.messaging;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mahedi.product.config.RabbitMQConfig;
import org.mahedi.product.entity.Product;
import org.mahedi.product.event.ProductEvents.OrderCreatedEvent;
import org.mahedi.product.event.ProductEvents.OrderItemEvent;
import org.mahedi.product.event.ProductEvents.StockAdjustmentEvent;
import org.mahedi.product.event.ProductEvents.StockResultEvent;
import org.mahedi.product.repository.ProductRepository;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.shaded.com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        // no Eureka / Config Server needed in tests
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "spring.cloud.config.enabled=false"
})
// load rabbit auto configuration like RabbitTemplate, RabbitAdmin, etc.
@Testcontainers
public class ProductMessagingIT {
    public static final String STOCK_RESULT_QUEUE = "stock.result.queue";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    private final ObjectMapper mapper = new ObjectMapper();
    @Autowired
    AmqpAdmin amqpAdmin;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private ProductRepository productRepository;


    /*
      Create test based on two listening events: OrderCreatedEvent, StockAdjustmentEvent and the effect on product service,repo etc.
    */

    @BeforeEach
    void setup() {

        // clear the database before each test
        productRepository.deleteAll();

        // create the queue
        Queue queue = new Queue(STOCK_RESULT_QUEUE, false, false, false);
        amqpAdmin.declareQueue(queue);

        // create the binding
        amqpAdmin.declareBinding(
                BindingBuilder.bind(queue)
                        .to(new TopicExchange(RabbitMQConfig.PRODUCT_EXCHANGE))
                        .with(RabbitMQConfig.STOCK_RESULT_ROUTING_KEY)
        );

        // purge the queue before each test
        amqpAdmin.purgeQueue(STOCK_RESULT_QUEUE);

    }

    @Test
    void whenOrderCreatedAndStockAvailable_thenReserveStockAndPublishSuccessEvent() throws IOException {
        // Create a product in db
        Product product = product("SKU-001", 10);
        productRepository.save(product);


        // replicate the OrderCreatedEvent that would be sent from Order service
        UUID orderId = UUID.randomUUID();
        OrderCreatedEvent event = orderCreatedEvent(orderId, product.getId(), 3);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                event
        );

        // Wait for the stock to be adjusted in the database and check if the stock is reduced by 3
        await().atMost(5, SECONDS).untilAsserted(() -> {
            Integer adjustedStock = productRepository.findById(product.getId())
                    .orElseThrow()
                    .getStock();
            assertThat(adjustedStock).isEqualTo(7);
        });


        // Checking if the StockResultEvent was published with correct orderId and success = true
        Message message = rabbitTemplate.receive(STOCK_RESULT_QUEUE, 5000);
        assert message != null;
        StockResultEvent stockResultEvent = mapper.readValue(message.getBody(), StockResultEvent.class);

        assertThat(stockResultEvent.orderId()).isEqualTo(orderId);
        assertThat(stockResultEvent.success()).isTrue();

    }


    @Test
    void whenOrderCreatedAndInsufficientStock_thenLeaveStockUnchangedAndPublishFailureEvent() throws IOException {
        // Create a product in db
        Product product = product("SKU-001", 10);
        productRepository.save(product);


        // replicate the OrderCreatedEvent that would be sent from Order service
        UUID orderId = UUID.randomUUID();
        OrderCreatedEvent event = orderCreatedEvent(orderId, product.getId(), 12);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EXCHANGE,
                RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                event
        );

        // Wait for the stock to be adjusted in the database and check if the stock is unchanged (still 10)
        await().atMost(5, SECONDS).untilAsserted(() -> {
            Integer adjustedStock = productRepository.findById(product.getId())
                    .orElseThrow()
                    .getStock();
            assertThat(adjustedStock).isEqualTo(10);
        });


        // Checking if the StockResultEvent was published with correct orderId and success = false
        Message message = rabbitTemplate.receive(STOCK_RESULT_QUEUE, 5000);
        StockResultEvent stockResultEvent = mapper.readValue(message.getBody(), StockResultEvent.class);

        assertThat(stockResultEvent.orderId()).isEqualTo(orderId);
        assertThat(stockResultEvent.success()).isFalse();

    }

    @Test
    void whenStockAdjustmentEventReceived_releasesStockBackToProduct() {
        Product product = product("SKU-001", 7);
        productRepository.save(product);

        // sending a stock adjustment event to release 3 units back to the product stock
        UUID orderId = UUID.randomUUID();
        StockAdjustmentEvent event = stockAdjustmentEvent(orderId, product.getId(), 3);
        List<OrderItemEvent> items = event.items();
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.ORDER_EXCHANGE,
                RabbitMQConfig.STOCK_ADJUSTMENT_ROUTING_KEY,
                event
        );

        // Wait for the stock to be adjusted in the database and check if the stock is updated (now 10)
        await().atMost(5, SECONDS).untilAsserted(() -> {
            Integer adjustedStock = productRepository.findById(product.getId())
                    .orElseThrow()
                    .getStock();
            assertThat(adjustedStock).isEqualTo(10);
        });

    }

    private OrderCreatedEvent orderCreatedEvent(UUID orderId, UUID productId, int quantity) {
        return new OrderCreatedEvent(
                orderId,
                List.of(new OrderItemEvent(productId, quantity))
        );
    }

    private StockAdjustmentEvent stockAdjustmentEvent(UUID orderId, UUID productId, int quantity) {
        return new StockAdjustmentEvent(
                orderId,
                List.of(new OrderItemEvent(productId, quantity))
        );
    }


    private Product product(String sku, int stock) {
        return Product.builder()
                .name("Product " + sku)
                .sku(sku)
                .price(1000L)
                .stock(stock)
                .build();
    }

}
