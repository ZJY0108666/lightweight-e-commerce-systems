package com.ec.platform.menu;

public record MerchantDailyMenuItemDto(
        Long id,
        Long spuId,
        String title,
        String mainImage,
        long priceCents,
        int quota,
        int soldCount,
        int subscriptionPortions,
        int remaining,
        int sortOrder
) {
}
