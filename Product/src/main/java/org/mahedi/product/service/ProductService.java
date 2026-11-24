package org.mahedi.product.service;

import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.event.ProductEvents.OrderItemEvent;

import java.util.List;
import java.util.UUID;

public interface ProductService {
    List<ProductResponseDto> findAllProducts();
    ProductResponseDto findProductById(UUID productId);
    ProductResponseDto findProductBySku(String sku);
    ProductResponseDto createProduct(ProductCreateDto product);
    ProductResponseDto updateProduct(UUID productId, ProductCreateDto product);
    String deleteProduct(UUID productId);
    void reserveStock(UUID orderId, List<OrderItemEvent> items);
    void adjustStock(List<OrderItemEvent> items);
}
