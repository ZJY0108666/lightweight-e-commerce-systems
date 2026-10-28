package com.ec.platform.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PayRequest(
        @NotBlank(message = "请选择支付结果")
        @Pattern(regexp = "SUCCESS|FAILURE", message = "支付结果不合法")
        String result
) {
}
