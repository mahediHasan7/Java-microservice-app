package org.mahedi.user.client;


import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.mahedi.user.dto.OrderResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.ArrayList;
import java.util.List;

@FeignClient(name = "orders-ws")
public interface OrderServiceClient {
    @GetMapping("/orders/users/{id}")
    // Resilience4j
    @Retry(name = "orders-ws")
    @CircuitBreaker(name = "orders-ws", fallbackMethod = "getOrdersByUserIdFallback")
    List<OrderResponseDto> getOrdersByUserId(@PathVariable Long id);

    ;


    default List<OrderResponseDto> getOrdersByUserIdFallback(Long id, Throwable exception) {

        return new ArrayList<>();

    }
}