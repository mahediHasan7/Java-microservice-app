package org.mahedi.order.client;


import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.mahedi.order.dto.ProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "products-ws")
public interface ProductServiceClient {
    @GetMapping("/products/{productId}")
    // Resilience4j
    @Retry(name = "products-ws")
    @CircuitBreaker(name = "products-ws", fallbackMethod = "getProductByIdFallback")
    ProductResponse getProductById(@PathVariable UUID productId);

    default ProductResponse getProductByIdFallback(UUID productId, Throwable exception) {
        throw new RuntimeException("Product service is currently unavailable. Please try again later.");
    }
}
