package com.ec.platform.admin;

import java.util.Map;

public record AdminOverviewDto(
        long consumers,
        long merchants,
        long disabledUsers,
        long productsOnSale,
        long productsOffSale,
        long productsForcedOff,
        long totalOrders,
        Map<String, Long> ordersByStatus,
        long totalAfterSales,
        Map<String, Long> afterSalesByStatus,
        long totalReviews,
        long hiddenReviews,
        long pendingReports,
        long revenueCents
) {
}
