package com.ec.platform.prep;

import java.util.List;

public record MerchantPrepItemDto(
        Long spuId,
        String title,
        String mainImage,
        boolean onMenu,
        Integer quota,
        int soldCount,
        int subscriptionPortions,
        int totalPortions,
        List<PrepSlotDto> slots,
        int recipeCount
) {
}
