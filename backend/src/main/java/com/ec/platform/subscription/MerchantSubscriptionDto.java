package com.ec.platform.subscription;

import java.time.LocalDate;
import java.util.List;

public record MerchantSubscriptionDto(
        Long id,
        String userNickname,
        String userPhone,
        Long spuId,
        String spuTitle,
        String pickupSlot,
        List<String> weekdays,
        LocalDate startDate,
        int quantity,
        SubscriptionStatus status,
        String statusLabel
) {
}
