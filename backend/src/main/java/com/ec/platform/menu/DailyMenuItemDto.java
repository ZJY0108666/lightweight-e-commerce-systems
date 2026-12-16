package com.ec.platform.menu;

public record DailyMenuItemDto(
        Long spuId,
        String title,
        String subtitle,
        String mainImage,
        long priceCents,
        Long defaultSkuId,
        int calories,
        int proteinGrams,
        String dietTags,
        String goalTags,
        int quota,
        int soldCount,
        int subscriptionPortions,
        int remaining,
        boolean soldOut,
        int totalStock,
        String allergens
) {
}
