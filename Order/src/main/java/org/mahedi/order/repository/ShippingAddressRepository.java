package org.mahedi.order.repository;

import org.mahedi.order.entity.ShippingAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;


@Repository
public interface ShippingAddressRepository extends JpaRepository<ShippingAddress, UUID> {

}
