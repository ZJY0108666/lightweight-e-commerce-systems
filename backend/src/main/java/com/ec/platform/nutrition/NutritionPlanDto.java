package com.ec.platform.nutrition;

import java.time.LocalDate;
import java.util.List;

public record NutritionPlanDto(
        Long shopId,
        String shopName,
        LocalDate startDate,
        LocalDate endDate,
        String goal,
        String goalLabel,
        boolean profileConfigured,
        int dailyCalorieTarget,
        int mealCalorieTarget,
        int dailyProteinTargetGrams,
        int mealProteinTargetGrams,
        int mealCarbsTargetGrams,
        List<String> allergens,
        List<String> dietTags,
        List<NutritionPlanDayDto> days,
        String note
) {
}
