package com.ec.platform.catalog;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateStockRequest(
        @NotNull(message = "库存数不能为空")
        @Min(value = 0, message = "库存不能为负") Integer stock,
        @NotBlank(message = "调整原因不能为空")
        @Size(max = 200, message = "调整原因最多 200 字") String reason
) {
}
