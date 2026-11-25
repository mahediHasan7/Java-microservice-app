package org.mahedi.order.entity;

import jakarta.persistence.*;
import lombok.*;
import org.mahedi.order.enums.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
@Data
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, name = "user_id")
    private Long userId;

    @Column(nullable = false, name = "user_email")
    private String userEmail;

    @Column(nullable = false, name = "user_name")
    private String userName;

    @Column(nullable = false, name = "total_amount")
    private Long totalAmount;

    @Column(nullable = false, name = "status")
    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(name = "checkout_url", length = 2048)
    private String checkoutUrl;

    @Column(nullable = false, name = "created_at")
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<OrderItem> orderItems;

    @ManyToOne(fetch = FetchType.EAGER, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "shipping_address_id", referencedColumnName = "id", nullable = false)
    private ShippingAddress shippingAddress;
}


