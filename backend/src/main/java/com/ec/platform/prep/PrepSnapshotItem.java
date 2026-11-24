package com.ec.platform.prep;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "prep_snapshot_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_prep_snapshot_items_snapshot_spu",
                columnNames = {"snapshot_id", "spu_id"}))
@Getter
@Setter
@NoArgsConstructor
public class PrepSnapshotItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private PrepSnapshot snapshot;

    @Column(name = "spu_id", nullable = false)
    private Long spuId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "main_image", length = 300)
    private String mainImage;

    @Column(name = "on_menu", nullable = false)
    private boolean onMenu;

    @Column(name = "sold_count", nullable = false)
    private int soldCount;

    @Column(name = "subscription_portions", nullable = false)
    private int subscriptionPortions;

    @Column(name = "total_portions", nullable = false)
    private int totalPortions;

    @Column(name = "slots_text", length = 300)
    private String slotsText;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
