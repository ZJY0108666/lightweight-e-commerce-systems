package com.ec.platform.prep;

public record PrepSnapshotItemDto(
        Long spuId,
        String title,
        String mainImage,
        boolean onMenu,
        int soldCount,
        int subscriptionPortions,
        int totalPortions,
        String slotsText
) {
}
