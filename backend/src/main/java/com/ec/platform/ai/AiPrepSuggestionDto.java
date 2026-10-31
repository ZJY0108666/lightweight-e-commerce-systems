package com.ec.platform.ai;

public record AiPrepSuggestionDto(
        Long spuId,
        String title,
        double avgDailyPortions,
        int salesDays,
        String confidence,
        int subscriptionPortions,
        int suggestedPortions,
        int quota,
        int soldToday,
        int remaining
) {
}
