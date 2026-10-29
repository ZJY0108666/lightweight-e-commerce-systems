package com.ec.platform.catalog;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveSkuRequest(
        Long id,
        @NotBlank(message = "SKU 名称不能为空")
        @Size(max = 50, message = "SKU 名称最多 50 字") String name,
        @Min(value = 1, message = "SKU 价格必须大于 0") long priceCents,
        @Min(value = 0, message = "库存不能为负") int stock,
        Boolean active
) {
}
