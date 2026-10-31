package com.ec.platform.admin;

import java.time.LocalDate;

public record AdminDailyTrendDto(
        LocalDate date,
        long orders,
        long revenueCents,
        long newUsers,
        long afterSales
) {
}
