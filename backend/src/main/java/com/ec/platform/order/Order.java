package com.ec.platform.order;

import com.ec.platform.state.OrderStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_orders_order_no", columnNames = "order_no"),
                @UniqueConstraint(name = "uk_orders_user_request", columnNames = {"user_id", "client_request_id"})
        },
        indexes = {
                @Index(name = "idx_orders_shop_created", columnList = "shop_id, created_at"),
                @Index(name = "idx_orders_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_orders_status_cancel", columnList = "status, cancel_deadline"),
                @Index(name = "idx_orders_status_auto_confirm", columnList = "status, auto_confirm_deadline"),
                @Index(name = "idx_orders_pickup", columnList = "shop_id, pickup_date, fulfillment_type, status")
        })
@Getter
@Setter
@NoArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING_PAYMENT;

    @Column(name = "total_cents", nullable = false)
    private long totalCents;

    @Column(nullable = false, length = 30)
    private String receiver;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(name = "address_line", nullable = false, length = 300)
    private String addressLine;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_type", nullable = false, length = 20)
    private FulfillmentType fulfillmentType = FulfillmentType.DELIVERY;

    @Column(name = "pickup_slot", length = 30)
    private String pickupSlot;

    @Column(name = "pickup_date")
    private LocalDate pickupDate;

    @Column(name = "pickup_code", length = 6)
    private String pickupCode;

    @Column(name = "picked_up_at")
    private LocalDateTime pickedUpAt;

    @Column(name = "picked_up_by")
    private Long pickedUpBy;

    @Column(name = "picked_up_by_name", length = 50)
    private String pickedUpByName;

    @Column(name = "logistics_company", length = 50)
    private String logisticsCompany;

    @Column(name = "logistics_no", length = 50)
    private String logisticsNo;

    @Column(name = "client_request_id", length = 64)
    private String clientRequestId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancel_deadline")
    private LocalDateTime cancelDeadline;

    @Column(name = "auto_confirm_deadline")
    private LocalDateTime autoConfirmDeadline;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id asc")
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }
}
