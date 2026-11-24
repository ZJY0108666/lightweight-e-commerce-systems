package com.ec.platform.nutrition;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record PlanDaySelection(
        @NotNull(message = "计划日期不能为空")
        LocalDate date,

        @NotNull(message = "计划菜品不能为空")
        Long spuId
) {
}
