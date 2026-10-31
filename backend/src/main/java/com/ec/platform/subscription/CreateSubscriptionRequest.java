package com.ec.platform.subscription;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateSubscriptionRequest(
        @NotNull(message = "请选择订阅商品") Long spuId,
        @NotNull(message = "请选择自提时段") String pickupSlot,
        @NotEmpty(message = "请至少选择一个取餐日")
        @Size(max = 7, message = "取餐日不能超过 7 个")
        List<String> weekdays,
        @NotNull(message = "请选择开始日期") LocalDate startDate,
        @Min(value = 1, message = "每餐至少 1 份")
        @Max(value = 10, message = "每餐最多 10 份") int quantity
) {
}
