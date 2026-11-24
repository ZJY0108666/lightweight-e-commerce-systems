package com.ec.platform.nutrition;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PlanSubscribeRequest(
        @NotNull(message = "请选择店铺")
        Long shopId,

        @NotBlank(message = "请选择自提时段")
        String pickupSlot,

        @Min(value = 1, message = "每餐至少 1 份")
        @Max(value = 10, message = "每餐最多 10 份")
        int quantity,

        @NotEmpty(message = "请至少选择一天")
        @Size(max = 7, message = "一周最多选择 7 天")
        @Valid
        List<PlanDaySelection> days
) {
}
