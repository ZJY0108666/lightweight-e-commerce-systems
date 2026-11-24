package com.ec.platform.nutrition;

import java.time.LocalDate;
import java.util.List;

public record NutritionPlanDayDto(
        LocalDate date,
        String weekday,
        boolean menuPublished,
        NutritionPlanDishDto selected,
        List<NutritionPlanDishDto> alternatives,
        String note
) {
}
