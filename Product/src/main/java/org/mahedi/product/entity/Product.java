package org.mahedi.product.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
@Data
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Double price;

    @Column(length = 1000)
    private String description;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private Integer stock;
}



// demo json body for a product example:
//
//{
//    "name": "Wireless Headphones",
//    "price": 99.99,
//    "description": "High-quality wireless headphones with noise cancellation.",
//    "imageUrl": "https://example.com/images/wireless-headphones.jpg",
//    "sku": "WH-12345",
//    "stock": 50
//}