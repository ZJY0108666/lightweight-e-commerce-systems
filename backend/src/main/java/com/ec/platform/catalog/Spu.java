package com.ec.platform.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "spus")
@Getter
@Setter
@NoArgsConstructor
public class Spu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 200)
    private String subtitle;

    @Column(length = 2000)
    private String description;

    @Column(name = "main_image", length = 300)
    private String mainImage;

    @Column(nullable = false)
    private int calories;

    @Column(name = "protein_grams", nullable = false)
    private int proteinGrams;

    @Column(name = "carbs_grams", nullable = false)
    private int carbsGrams;

    @Column(name = "fat_grams", nullable = false)
    private int fatGrams;

    @Column(length = 200)
    private String allergens;

    @Column(name = "diet_tags", length = 200)
    private String dietTags;

    @Column(name = "goal_tags", length = 200)
    private String goalTags;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SpuStatus status = SpuStatus.ON_SALE;

    @Enumerated(EnumType.STRING)
    @Column(name = "pre_force_status", length = 20)
    private SpuStatus preForceStatus;

    @Column(name = "force_off_reason", length = 300)
    private String forceOffReason;

    @Column(name = "force_off_at")
    private LocalDateTime forceOffAt;

    @Column(name = "forced_off_by")
    private Long forcedOffBy;

    @OneToMany(mappedBy = "spu", cascade = CascadeType.ALL, orphanRemoval = true)
    @org.hibernate.annotations.BatchSize(size = 50)
    @OrderBy("id asc")
    private List<Sku> skus = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public void addSku(Sku sku) {
        skus.add(sku);
        sku.setSpu(this);
    }
}
