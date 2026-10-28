package com.ec.platform.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderItemRequest(
        @NotNull(message = "商品规格不能为空") Long skuId,
        @Min(value = 1, message = "购买数量至少为 1") @Max(value = 99, message = "单件商品最多 99 件")
        int quantity
) {
}
