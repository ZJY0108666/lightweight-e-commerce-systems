package com.ec.platform.catalog;

public record ProductSummaryDto(
        Long id,
        String title,
        String subtitle,
        String mainImage,
        long priceCents,
        int totalStock,
        boolean soldOut,
        boolean valid,
        Long categoryId,
        String categoryName,
        int calories,
        int proteinGrams,
        String dietTags,
        String goalTags,
        Long shopId,
        String shopName,
        String allergens
) {
}
