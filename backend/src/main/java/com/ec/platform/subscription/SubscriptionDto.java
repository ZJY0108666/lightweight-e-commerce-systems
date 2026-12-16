package com.ec.platform.subscription;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SubscriptionDto(
        Long id,
        Long spuId,
        String spuTitle,
        String pickupSlot,
        List<String> weekdays,
        LocalDate startDate,
        int quantity,
        long unitPriceCents,
        long weeklyPriceCents,
        LocalDateTime paidAt,
        SubscriptionStatus status,
        String statusLabel,
        LocalDateTime createdAt,
        Long shopId,
        String shopName
) {
}
