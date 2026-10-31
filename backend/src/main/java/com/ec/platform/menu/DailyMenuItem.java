package com.ec.platform.menu;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "daily_menu_items", uniqueConstraints =
        @UniqueConstraint(name = "uk_daily_menu_item_spu", columnNames = {"menu_id", "spu_id"}))
@Getter
@Setter
@NoArgsConstructor
public class DailyMenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "menu_id", nullable = false)
    private Long menuId;

    @Column(name = "spu_id", nullable = false)
    private Long spuId;

    @Column(nullable = false)
    private int quota;

    @Column(name = "sold_count", nullable = false)
    private int soldCount;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
