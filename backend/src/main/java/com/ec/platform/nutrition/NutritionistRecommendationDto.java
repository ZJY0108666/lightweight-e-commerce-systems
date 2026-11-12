package com.ec.platform.nutrition;

import java.time.LocalDate;
import java.util.List;

public record NutritionistRecommendationDto(
        boolean profileConfigured,
        String healthSummary,
        LocalDate menuDate,
        boolean menuPublished,
        int mealCalorieTarget,
        int mealProteinTargetGrams,
        List<NutritionSuggestionItemDto> items,
        int totalCalories,
        int totalProteinGrams,
        String summary,
        boolean aiGenerated,
        String disclaimer
) {
}
