package org.mahedi.order.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mahedi.order.entity.Order;
import org.mahedi.order.entity.OrderItem;
import org.mahedi.order.entity.ShippingAddress;
import org.mahedi.order.enums.OrderStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;


import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE) // use the container, not default H2
@Testcontainers
class OrderRepositoryIT {

    @Container
    @ServiceConnection
    // use the application.properties database connection for the container, so Spring Boot can connect to it
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    OrderRepository orderRepository;
    @Autowired
    EntityManager entityManager;

    @Test
    void save_persistsOrderWithItemsAndShippingAddress() {
        // save puts the entity in the persistence context, and flush() forces the SQL INSERT to be executed immediately
        Order saved = orderRepository.saveAndFlush(newOrder(1L));
        // Clear the persistence context (JPA's first-level cache of managed entities) so previously loaded/saved objects are detached and the next find() performs a real database query
        entityManager.clear();

        Order loaded = orderRepository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getId()).isNotNull();
        assertThat(loaded.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(loaded.getShippingAddress()).isNotNull();
        assertThat(loaded.getOrderItems()).hasSize(1);
        // Check the first order item
        assertThat(loaded.getOrderItems().get(0).getSku()).isEqualTo("KB-001");
    }

    @Test
    void getOrdersByUserId_returnsOnlyThatUsersOrders() {
        orderRepository.save(newOrder(1L));
        orderRepository.save(newOrder(1L));
        orderRepository.save(newOrder(2L));
        orderRepository.flush(); // force the SQL INSERTs to be executed immediately to put into the database
        entityManager.clear(); // clear the persistence context so the next query is from real database, not the first-level cache

        List<Order> orders = orderRepository.getOrdersByUserId(1L);

        assertThat(orders).hasSize(2);
        assertThat(orders).allMatch(o -> o.getUserId().equals(1L)); // both orders should have userId 1L
    }

    // ---------- test data ----------

    private Order newOrder(Long userId) {
        Order order = new Order();
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(2000L);
        order.setCreatedAt(LocalDateTime.now());
        order.setUserId(userId);
        order.setUserEmail("user" + userId + "@test.com");
        order.setUserName("Test User " + userId);

        ShippingAddress address = new ShippingAddress();
        address.setStreet("1 Main St");
        address.setCity("Test City");
        address.setState("Some State");
        address.setCountry("Some Country");
        address.setPostalCode("12345");
        order.setShippingAddress(address);

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProductId(UUID.randomUUID());
        item.setSku("KB-001");
        item.setQuantity(2);
        item.setUnitPrice(1000L);
        item.setSubtotal(2000L);
        order.setOrderItems(new ArrayList<>(List.of(item))); // mutable: Hibernate wraps this collection

        return order;
    }
}