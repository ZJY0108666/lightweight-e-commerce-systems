package com.ec.platform.pickup;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "subscription_pickups",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_subscription_pickups_sub_date",
                        columnNames = {"subscription_id", "pickup_date"}),
                @UniqueConstraint(name = "uk_subscription_pickups_shop_date_code",
                        columnNames = {"shop_id", "pickup_date", "code"})
        },
        indexes = {
                @Index(name = "idx_subscription_pickups_shop_date",
                        columnList = "shop_id,pickup_date,status"),
                @Index(name = "idx_subscription_pickups_user_date",
                        columnList = "user_id,pickup_date")
        })
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionPickup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Column(name = "pickup_date", nullable = false)
    private LocalDate pickupDate;

    @Column(name = "pickup_slot", nullable = false, length = 30)
    private String pickupSlot;

    @Column(name = "spu_id", nullable = false)
    private Long spuId;

    @Column(name = "spu_title", nullable = false, length = 100)
    private String spuTitle;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, length = 6)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PickupStatus status = PickupStatus.READY;

    @Column(name = "picked_up_at")
    private LocalDateTime pickedUpAt;

    @Column(name = "picked_up_by")
    private Long pickedUpBy;

    @Column(name = "picked_up_by_name", length = 50)
    private String pickedUpByName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
