package com.ec.platform.review;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "reviews", uniqueConstraints = {
        @UniqueConstraint(name = "uk_reviews_order_item", columnNames = "order_item_id")
}, indexes = {
        @Index(name = "idx_reviews_spu", columnList = "spu_id, hidden, created_at"),
        @Index(name = "idx_reviews_shop", columnList = "shop_id, created_at")
})
@Getter
@Setter
@NoArgsConstructor
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_item_id", nullable = false)
    private Long orderItemId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_nickname", length = 50)
    private String userNickname;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Column(name = "spu_id", nullable = false)
    private Long spuId;

    @Column(name = "sku_id", nullable = false)
    private Long skuId;

    @Column(name = "spu_title", nullable = false, length = 100)
    private String spuTitle;

    @Column(name = "sku_name", nullable = false, length = 50)
    private String skuName;

    @Column(name = "main_image", length = 300)
    private String mainImage;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(length = 600)
    private String images;

    @Column(nullable = false)
    private boolean hidden = false;

    @Column(name = "hidden_reason", length = 300)
    private String hiddenReason;

    @Column(name = "hidden_at")
    private LocalDateTime hiddenAt;

    @Column(name = "hidden_by")
    private Long hiddenBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
