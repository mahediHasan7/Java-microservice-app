package org.mahedi.product.repository;

import jakarta.validation.constraints.NotBlank;
import org.mahedi.product.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;


@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {
    boolean existsBySku(@NotBlank String sku);
    Optional<Product> findBySku(String sku);
}
