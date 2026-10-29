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
        List<MerchantSkuDto> skus
) {
}
