package com.ec.platform.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "shops")
@Getter
@Setter
@NoArgsConstructor
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(length = 300)
    private String intro;

    @Column(length = 100)
    private String contact;

    @Column(name = "return_address", length = 300)
    private String returnAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShopStatus status = ShopStatus.ACTIVE;

    @Column(name = "status_reason", length = 200)
    private String statusReason;

    @Column(name = "status_changed_at")
    private LocalDateTime statusChangedAt;
}
