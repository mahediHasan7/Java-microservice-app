package org.mahedi.payment.dto;

import lombok.*;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class PaymentResponse {
    private UUID orderId;
    private String paymentIntentId;
    private String status;
    private Long amount;
    private String currency;
    private String customerEmail;
}
