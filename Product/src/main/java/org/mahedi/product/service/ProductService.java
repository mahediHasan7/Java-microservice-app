package org.mahedi.product.service;

import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.event.OrderItemEvent;

import java.util.List;
import java.util.UUID;

public interface ProductService {
    List<ProductResponseDto> findAllProducts();
    ProductResponseDto findProductById(UUID productId);
    ProductResponseDto findProductBySku(String sku);
    ProductResponseDto createProduct(ProductCreateDto product);
    ProductResponseDto updateProduct(UUID productId, ProductCreateDto product);
    String deleteProduct(UUID productId);
    boolean reserveStock(List<OrderItemEvent> items);
}
