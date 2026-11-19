package org.mahedi.photoappapiuser.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ShippingAddressResponseDto {
    private UUID id;
    private String street;
    private String city;
    private String state;
    private String country;
    private String postalCode;
}
