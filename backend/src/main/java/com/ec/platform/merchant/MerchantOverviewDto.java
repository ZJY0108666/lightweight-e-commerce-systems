package com.ec.platform.merchant;

public record MerchantOverviewDto(
        long totalOrders,
        long pendingShipmentOrders,
        long pendingReceiptOrders,
        long completedOrders,
        long refundedOrders,
        long activeAfterSales,
        long totalReviews,
        long unrepliedReviews,
        long revenueCents
) {
}
