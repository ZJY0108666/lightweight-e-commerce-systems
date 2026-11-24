package com.ec.platform.prep;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 截单锁定版：把锁定时的备餐单、采购单和统计值固化下来，
 * 之后的订单/订阅变动只作为差值提示，不改变厨房打印依据。
 */
@Entity
@Table(name = "prep_snapshots",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_prep_snapshots_shop_date",
                columnNames = {"shop_id", "prep_date"}))
@Getter
@Setter
@NoArgsConstructor
public class PrepSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Column(name = "prep_date", nullable = false)
    private LocalDate prepDate;

    @Column(name = "cutoff_at")
    private LocalDateTime cutoffAt;

    @Column(name = "subscription_portions", nullable = false)
    private int subscriptionPortions;

    @Column(name = "sold_count", nullable = false)
    private int soldCount;

    @Column(name = "total_portions", nullable = false)
    private int totalPortions;

    @Column(name = "purchase_note", length = 200)
    private String purchaseNote;

    @Column(name = "locked_at", nullable = false)
    private LocalDateTime lockedAt;

    @Column(name = "locked_by", nullable = false)
    private Long lockedBy;

    @Column(name = "locked_by_name", length = 50)
    private String lockedByName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder asc, id asc")
    private List<PrepSnapshotItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder asc, id asc")
    private List<PrepSnapshotLine> lines = new ArrayList<>();

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (lockedAt == null) {
            lockedAt = now;
        }
    }

    public void addItem(PrepSnapshotItem item) {
        items.add(item);
        item.setSnapshot(this);
    }

    public void addLine(PrepSnapshotLine line) {
        lines.add(line);
        line.setSnapshot(this);
    }
}
