package com.ec.platform.ai;

import java.time.LocalDate;
import java.util.List;

public record AiDailyBriefDto(
        LocalDate date,
        long todayOrders,
        long todayRevenueCents,
        long yesterdayOrders,
        long yesterdayRevenueCents,
        int menuItems,
        int soldPortions,
        int subscriptionPortions,
        int lowStockCount,
        int negativeReviews,
        double averageRating,
        List<AiPrepSuggestionDto> prepSuggestions,
        List<AiTopItemDto> topItems,
        List<AiReviewInsightDto> priorityReviews,
        String summary,
        boolean aiPolished
) {
}
