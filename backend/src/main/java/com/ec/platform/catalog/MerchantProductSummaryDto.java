package com.ec.platform.catalog;

import java.time.LocalDateTime;

public record MerchantProductSummaryDto(
        Long id,
        String title,
        String subtitle,
        String mainImage,
        Long categoryId,
        String categoryName,
        SpuStatus status,
        String statusLabel,
        String forceOffReason,
        long minPriceCents,
        int totalStock,
        int skuCount,
        LocalDateTime createdAt
) {
}
