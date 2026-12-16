package com.ec.platform.order;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "order_items", indexes = {
        @Index(name = "idx_order_items_spu", columnList = "spu_id")
})
@Getter
@Setter
@NoArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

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

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "subtotal_cents", nullable = false)
    private long subtotalCents;

    @Column(nullable = false)
    private boolean reviewed = false;
}
