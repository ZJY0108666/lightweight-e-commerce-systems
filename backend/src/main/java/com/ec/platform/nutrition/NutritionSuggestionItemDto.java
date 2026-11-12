package com.ec.platform.nutrition;

public record NutritionSuggestionItemDto(
        Long spuId,
        String title,
        String mainImage,
        long priceCents,
        Long defaultSkuId,
        int calories,
        int proteinGrams,
        String reason,
        int remaining
) {
}
