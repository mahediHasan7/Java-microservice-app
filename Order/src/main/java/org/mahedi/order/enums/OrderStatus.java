package org.mahedi.order.enums;

public enum OrderStatus {
    PENDING,          // order created, waiting for stock result
    STOCK_RESERVED,   // stock OK, payment requested, waiting for Payment to respond
    PAYMENT_PENDING,  // Stripe session exists, customer hasn't paid yet
    PAYMENT_FAILED,   // charge failed or session expired
    PAID,             // payment succeeded (replaces CONFIRMED)
    SHIPPED,
    DELIVERED,
    REFUNDED,
    CANCELLED
}