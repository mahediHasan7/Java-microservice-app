package org.mahedi.product.event;

import java.util.List;
import java.util.UUID;

public final class ProductEvents {
    private ProductEvents() {
    }

    public record OrderCreatedEvent(UUID orderId, List<OrderItemEvent> items){ }

    public record OrderItemEvent(UUID productId, Integer quantity) { }

    public record StockResultEvent(UUID orderId, boolean success) { }

    public record StockAdjustmentEvent(UUID orderId, List<OrderItemEvent> items) { }
}
