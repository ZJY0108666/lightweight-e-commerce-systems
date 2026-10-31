package com.ec.platform.menu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SaveDailyMenuRequest(
        @NotNull(message = "菜单日期不能为空") LocalDate date,
        @NotNull(message = "截单时间不能为空") LocalDateTime cutoffAt,
        @Size(max = 200, message = "自提说明最多 200 字") String pickupNote,
        boolean published,
        @Size(max = 12, message = "每日菜单最多 12 款")
        @Valid List<Item> items
) {
    public record Item(
            @NotNull(message = "商品不能为空") Long spuId,
            @Min(value = 1, message = "份数至少为 1")
            @Max(value = 999, message = "份数最多 999") int quota,
            int sortOrder
    ) {
    }
}
