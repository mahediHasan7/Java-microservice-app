package org.mahedi.product.dto;

import lombok.*;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ProductResponseDto {
    private UUID id;
    private String name;
    private String sku;
    private Integer stock;
    private Double price;
    private String imageUrl;
    private String description;
}
