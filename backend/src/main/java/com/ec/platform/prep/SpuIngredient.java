package com.ec.platform.prep;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 单个商品（SPU）的每份原料用量。备餐采购单 = 每份用量 × 当天合计份数。
 */
@Entity
@Table(name = "spu_ingredients",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_spu_ingredients_spu_name_unit",
                columnNames = {"spu_id", "name", "unit"}),
        indexes = @Index(name = "idx_spu_ingredients_spu", columnList = "spu_id"))
@Getter
@Setter
@NoArgsConstructor
public class SpuIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "spu_id", nullable = false)
    private Long spuId;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "quantity_per_portion", nullable = false, precision = 10, scale = 3)
    private BigDecimal quantityPerPortion;

    @Column(nullable = false, length = 10)
    private String unit;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
