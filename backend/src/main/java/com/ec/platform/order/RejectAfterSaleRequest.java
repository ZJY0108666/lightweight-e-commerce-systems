package com.ec.platform.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectAfterSaleRequest(
        @NotBlank(message = "拒绝理由不能为空")
        @Size(max = 500, message = "拒绝理由最多 500 个字符")
        String reason
) {
}
