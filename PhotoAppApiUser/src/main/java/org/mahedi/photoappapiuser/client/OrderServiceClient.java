package org.mahedi.photoappapiuser.client;


import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.mahedi.photoappapiuser.dto.AlbumResponseDto;
import org.mahedi.photoappapiuser.dto.OrderResponseDto;
import org.modelmapper.internal.bytebuddy.implementation.bytecode.Throw;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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