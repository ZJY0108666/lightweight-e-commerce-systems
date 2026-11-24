package com.ec.platform.prep;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PurchaseItem(
        @NotBlank(message = "原料名称不能为空")
        @Size(max = 50, message = "原料名称最多 50 个字符")
        String name,

        @NotNull(message = "采购用量不能为空")
        @DecimalMin(value = "0.001", message = "采购用量必须大于 0")
        @DecimalMax(value = "1000000", message = "采购用量过大")
        BigDecimal quantity,

        @NotBlank(message = "单位不能为空")
        @Size(max = 10, message = "单位最多 10 个字符")
        String unit
) {
}
