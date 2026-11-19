package org.mahedi.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CreatePaymentRequest {
    @NotNull
    private UUID orderId;

    @NotNull
    @Positive
    private Long totalAmount;

    @NotNull
    private String currency;

    private String customerEmail;
}
