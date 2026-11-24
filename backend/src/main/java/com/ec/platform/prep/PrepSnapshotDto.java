package com.ec.platform.prep;

import java.time.LocalDateTime;
import java.util.List;

public record PrepSnapshotDto(
        Long id,
        LocalDateTime lockedAt,
        String lockedByName,
        LocalDateTime cutoffAt,
        int subscriptionPortions,
        int soldCount,
        int totalPortions,
        String purchaseNote,
        List<PrepSnapshotItemDto> items,
        List<PurchaseLineDto> purchaseLines
) {
}
