package com.ec.platform.pickup;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record MerchantPickupDto(
        Long id,
        String code,
        LocalDate pickupDate,
        String pickupSlot,
        Long spuId,
        String spuTitle,
        int quantity,
        PickupStatus status,
        String statusLabel,
        String source,
        String sourceLabel,
        String reference,
        String userNickname,
        String userPhone,
        LocalDateTime pickedUpAt,
        String pickedUpByName
) {
}
