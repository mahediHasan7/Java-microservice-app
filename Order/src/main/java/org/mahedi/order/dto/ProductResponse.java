package org.mahedi.order.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class ProductResponse {
    private UUID id;
    private String name;
    private String sku;
    private Long price;
    private Integer stock;
}

