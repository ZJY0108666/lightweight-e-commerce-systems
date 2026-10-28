package com.ec.platform.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartRequest(
        @NotNull(message = "请选择商品规格") Long skuId,
        @Min(value = 1, message = "数量至少为 1") @Max(value = 99, message = "单次最多 99 件") int quantity
) {
}
