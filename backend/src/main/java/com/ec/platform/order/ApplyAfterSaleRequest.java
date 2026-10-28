package com.ec.platform.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApplyAfterSaleRequest(
        @NotBlank(message = "请选择售后类型") String type,
        @NotBlank(message = "请填写售后原因")
        @Size(max = 500, message = "售后原因最多 500 个字符")
        String reason
) {
}
