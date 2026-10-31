package com.ec.platform.catalog;

import java.time.LocalDateTime;
import java.util.List;

public record MerchantProductDetailDto(
        Long id,
        String title,
        String subtitle,
        String description,
        String mainImage,
        Long categoryId,
        String categoryName,
        SpuStatus status,
        String statusLabel,
        String forceOffReason,
        LocalDateTime createdAt,
        int calories,
        int proteinGrams,
        int carbsGrams,
        int fatGrams,
        String allergens,
        String dietTags,
        String goalTags,
        List<MerchantSkuDto> skus
) {
}
