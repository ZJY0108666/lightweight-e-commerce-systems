package com.ec.platform.order;

import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "after_sales",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_after_sales_no", columnNames = "after_sale_no"),
                @UniqueConstraint(name = "uk_after_sales_order", columnNames = "order_id")
        },
        indexes = {
                @Index(name = "idx_after_sales_shop_created", columnList = "shop_id, created_at"),
                @Index(name = "idx_after_sales_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_after_sales_status_review", columnList = "status, review_deadline"),
                @Index(name = "idx_after_sales_status_return", columnList = "status, return_deadline"),
                @Index(name = "idx_after_sales_status_receipt", columnList = "status, receipt_deadline")
        })
@Getter
@Setter
@NoArgsConstructor
public class AfterSale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "after_sale_no", nullable = false, length = 40)
    private String afterSaleNo;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AfterSaleType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AfterSaleStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "pre_order_status", nullable = false, length = 30)
    private OrderStatus preOrderStatus;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "refund_amount_cents", nullable = false)
    private long refundAmountCents;

    @Column(name = "return_address", length = 300)
    private String returnAddress;

    @Column(name = "return_logistics_company", length = 50)
    private String returnLogisticsCompany;

    @Column(name = "return_logistics_no", length = 50)
    private String returnLogisticsNo;

    @Column(name = "exchange_sku_id")
    private Long exchangeSkuId;

    @Column(name = "exchange_sku_name", length = 100)
    private String exchangeSkuName;

    @Column(name = "exchange_quantity")
    private Integer exchangeQuantity;

    @Column(name = "reship_logistics_company", length = 50)
    private String reshipLogisticsCompany;

    @Column(name = "reship_logistics_no", length = 50)
    private String reshipLogisticsNo;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Column(name = "review_deadline")
    private LocalDateTime reviewDeadline;

    @Column(name = "return_deadline")
    private LocalDateTime returnDeadline;

    @Column(name = "receipt_deadline")
    private LocalDateTime receiptDeadline;

    @Column(name = "reship_remind_at")
    private LocalDateTime reshipRemindAt;

    @Column(name = "reship_reminded", nullable = false)
    private boolean reshipReminded = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "return_shipped_at")
    private LocalDateTime returnShippedAt;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
