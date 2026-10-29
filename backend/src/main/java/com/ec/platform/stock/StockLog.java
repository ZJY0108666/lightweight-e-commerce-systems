package com.ec.platform.stock;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "stock_logs", indexes =
        @Index(name = "idx_stock_logs_shop_created", columnList = "shop_id, created_at"))
@Getter
@Setter
@NoArgsConstructor
public class StockLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sku_id", nullable = false)
    private Long skuId;

    @Column(name = "spu_id", nullable = false)
    private Long spuId;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Column(name = "spu_title", nullable = false, length = 100)
    private String spuTitle;

    @Column(name = "sku_name", nullable = false, length = 50)
    private String skuName;

    @Column(name = "before_stock", nullable = false)
    private int beforeStock;

    @Column(name = "after_stock", nullable = false)
    private int afterStock;

    @Column(nullable = false)
    private int delta;

    @Column(nullable = false, length = 200)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StockChangeSource source;

    @Column(name = "operator_user_id")
    private Long operatorUserId;

    @Column(name = "operator_name", length = 50)
    private String operatorName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
