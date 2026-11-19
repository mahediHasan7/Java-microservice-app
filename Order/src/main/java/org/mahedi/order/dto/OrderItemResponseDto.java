package org.mahedi.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderItemResponseDto {
    private UUID id;
    private UUID productId;
    private String sku;
    private Integer quantity;
    private Double unitPrice;
    private Double subtotal;
}
