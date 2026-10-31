package com.ec.platform.subscription;

import java.time.LocalDate;
import java.util.List;

public record MerchantSubscriptionListDto(
        LocalDate date,
        int totalPortions,
        List<MerchantSubscriptionDto> subscriptions
) {
}
