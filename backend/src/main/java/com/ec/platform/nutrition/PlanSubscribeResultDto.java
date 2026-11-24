package com.ec.platform.nutrition;

import com.ec.platform.subscription.SubscriptionDto;

import java.util.List;

public record PlanSubscribeResultDto(
        List<SubscriptionDto> subscriptions,
        String summary,
        int totalPortions
) {
}
