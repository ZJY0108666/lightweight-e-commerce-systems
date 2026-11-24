package com.ec.platform.nutrition;

import java.util.List;

public record NutritionPlanDishDto(
        Long spuId,
        String title,
        String subtitle,
        String mainImage,
        long priceCents,
        int calories,
        int proteinGrams,
        int carbsGrams,
        int fatGrams,
        String dietTags,
        String goalTags,
        List<String> allergens,
        String reason
) {
}
