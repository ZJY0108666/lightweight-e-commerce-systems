package com.ec.platform.admin;

public record AdminTopProductDto(
        Long spuId,
        String title,
        Long shopId,
        String shopName,
        long quantity,
        long revenueCents
) {
}
