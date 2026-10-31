package com.ec.platform.admin;

import java.time.LocalDate;
import java.util.List;

public record AdminTrendDto(
        LocalDate from,
        LocalDate to,
        long totalOrders,
        long revenueCents,
        long newUsers,
        long totalAfterSales,
        List<AdminDailyTrendDto> daily,
        List<AdminTopProductDto> topProducts
) {
}
