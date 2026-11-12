package com.ec.platform.health;

import java.time.LocalDateTime;
import java.util.List;

public record HealthProfileDto(
        boolean configured,
        Integer heightCm,
        Double weightKg,
        String goal,
        String goalLabel,
        List<String> allergens,
        List<String> dietTags,
        Double bmi,
        String bmiLabel,
        Integer dailyCalorieTarget,
        Integer mealCalorieTarget,
        Integer dailyProteinTargetGrams,
        Integer mealProteinTargetGrams,
        LocalDateTime updatedAt
) {

    public static HealthProfileDto empty() {
        return new HealthProfileDto(false, null, null, null, null, List.of(), List.of(),
                null, null, null, null, null, null, null);
    }
}
