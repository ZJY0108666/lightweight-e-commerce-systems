package com.ec.platform.menu;

public record DailyMenuCandidateDto(
        Long spuId,
        String title,
        String mainImage,
        long priceCents,
        int calories,
        int proteinGrams,
        String dietTags,
        String goalTags,
        int totalStock,
        boolean selected,
        int quota
) {
}
