package com.ec.platform.admin;

import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.Spu;

import java.time.LocalDateTime;

public record AdminProductDto(
        Long id,
        Long shopId,
        String shopName,
        String title,
        String subtitle,
        String mainImage,
        Long categoryId,
        String categoryName,
        String status,
        String statusLabel,
        String forceOffReason,
        LocalDateTime forceOffAt,
        long minPriceCents,
        int totalStock,
        int skuCount,
        LocalDateTime createdAt
) {
    public static AdminProductDto from(Spu spu) {
        return new AdminProductDto(
                spu.getId(),
                spu.getShop().getId(),
                spu.getShop().getName(),
                spu.getTitle(),
                spu.getSubtitle(),
                spu.getMainImage(),
                spu.getCategory().getId(),
                spu.getCategory().getName(),
                spu.getStatus().name(),
                spu.getStatus().getLabel(),
                spu.getForceOffReason(),
                spu.getForceOffAt(),
                spu.getSkus().stream().filter(Sku::isActive)
                        .mapToLong(Sku::getPriceCents).min().orElse(0L),
                spu.getSkus().stream().filter(Sku::isActive)
                        .mapToInt(Sku::getStock).sum(),
                spu.getSkus().size(),
                spu.getCreatedAt()
        );
    }
}
