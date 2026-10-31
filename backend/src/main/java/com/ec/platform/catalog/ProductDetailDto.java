package com.ec.platform.catalog;

import java.util.List;

public record ProductDetailDto(
        Long id,
        String title,
        String subtitle,
        String description,
        String mainImage,
        Long categoryId,
        String categoryName,
        String shopName,
        long priceCents,
        int totalStock,
        boolean soldOut,
        List<SkuDto> skus,
        double averageRating,
        long reviewCount,
        int calories,
        int proteinGrams,
        int carbsGrams,
        int fatGrams,
        String allergens,
        String dietTags,
        String goalTags
) {
}
