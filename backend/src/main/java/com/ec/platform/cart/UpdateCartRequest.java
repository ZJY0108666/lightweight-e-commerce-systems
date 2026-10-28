package com.ec.platform.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UpdateCartRequest(
        @Min(value = 1, message = "数量至少为 1") @Max(value = 99, message = "单次最多 99 件") int quantity
) {
}
