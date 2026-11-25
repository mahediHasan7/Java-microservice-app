package org.mahedi.order.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderResponseDto {
    private UUID id;
    private Long userId;
    private String userEmail;
    private String userName;
    private Double totalAmount;
    private String status;
    private LocalDateTime createdAt;
    private List<OrderItemResponseDto> orderItems;
    private ShippingAddressResponseDto shippingAddress;
}
