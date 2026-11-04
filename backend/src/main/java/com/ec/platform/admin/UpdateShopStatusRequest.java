package com.ec.platform.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateShopStatusRequest(
        @NotBlank(message = "店铺状态不能为空")
        String status,
        @Size(max = 200, message = "状态原因最多 200 字")
        String reason
) {
}
