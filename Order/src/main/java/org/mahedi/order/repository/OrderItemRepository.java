package org.mahedi.order.repository;

import org.mahedi.order.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;


@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

}
