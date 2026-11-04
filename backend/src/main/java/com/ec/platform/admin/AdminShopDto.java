package com.ec.platform.admin;

import com.ec.platform.catalog.Shop;

import java.time.LocalDateTime;

public record AdminShopDto(
        Long id,
        String name,
        String intro,
        String contact,
        String returnAddress,
        String status,
        String statusLabel,
        String statusReason,
        LocalDateTime statusChangedAt,
        long merchantCount,
        long productCount
) {
    public static AdminShopDto from(Shop shop, long merchantCount, long productCount) {
        return new AdminShopDto(
                shop.getId(),
                shop.getName(),
                shop.getIntro(),
                shop.getContact(),
                shop.getReturnAddress(),
                shop.getStatus().name(),
                shop.getStatus().getLabel(),
                shop.getStatusReason(),
                shop.getStatusChangedAt(),
                merchantCount,
                productCount
        );
    }
}
