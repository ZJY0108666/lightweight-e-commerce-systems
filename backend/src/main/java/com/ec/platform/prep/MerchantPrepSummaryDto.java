package com.ec.platform.prep;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MerchantPrepSummaryDto(
        LocalDate date,
        String shopName,
        LocalDateTime generatedAt,
        boolean published,
        LocalDateTime cutoffAt,
        boolean cutoffPassed,
        int subscriptionPortions,
        int soldCount,
        int totalPortions,
        List<PrepSlotDto> slots,
        List<MerchantPrepItemDto> items,
        List<PurchaseLineDto> suggestedPurchaseLines,
        List<PurchaseLineDto> purchaseLines,
        boolean purchaseCustomized,
        String purchaseNote,
        PrepSnapshotDto lockedSnapshot,
        List<MissingRecipeDto> missingRecipes
) {
}
