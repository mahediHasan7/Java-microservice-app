package org.mahedi.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderCreateDto {
    @NotNull
    private Long userId;

    @NotNull
    private String userEmail;

    @NotEmpty
    @Valid
    private List<OrderItemDto> orderItems;

    @NotNull
    @Valid
    private ShippingAddressDto shippingAddress;
}


// based on the above here is a sample body for the order create dto
/*
{
    "userId": 1,
    "userEmail": "user@example.com",
    "items": [
        {
            "productId": 1,
            "quantity": 2
        },
        {
            "productId": 2,
            "quantity": 1
        }
    ],
    "shippingAddress": {
        "street": "123 Main St",
        "city": "Anytown",
        "state": "CA",
        "postalCode": "12345",
        "country": "USA"
    }
 }
 */