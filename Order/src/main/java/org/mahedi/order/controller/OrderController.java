package org.mahedi.order.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.mahedi.order.dto.CustomerIdentity;
import org.mahedi.order.dto.OrderCreateDto;
import org.mahedi.order.dto.OrderResponseDto;
import org.mahedi.order.service.JwtClaimsService;
import org.mahedi.order.service.OrderService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;
    private final JwtClaimsService jwtClaimsService;

    // POST /orders
    @PostMapping
    public ResponseEntity<OrderResponseDto> createOrder(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @Valid @RequestBody OrderCreateDto orderCreateDto) {
        CustomerIdentity customerIdentity = jwtClaimsService.extract(authorization);
        OrderResponseDto orderResponseDto = orderService.createOrder(orderCreateDto, customerIdentity);
        return ResponseEntity.ok(orderResponseDto);
    }

    // GET /orders/{id}
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponseDto> getOrderById(@PathVariable UUID id) {
        OrderResponseDto orderResponseDto = orderService.getOrderById(id);
        return ResponseEntity.ok(orderResponseDto);
    }

    // GET /orders/users/{userId}
    @GetMapping("/users/{userId}")
    public ResponseEntity<List<OrderResponseDto>> getOrdersByUserId(@PathVariable Long userId) {
        List<OrderResponseDto> orderResponseDto = orderService.getOrderByUserId(userId);
        return ResponseEntity.ok(orderResponseDto);
    }


    // This method triggers when a RuntimeException is thrown in the controller methods
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<String> handleProductException(RuntimeException exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }

}
