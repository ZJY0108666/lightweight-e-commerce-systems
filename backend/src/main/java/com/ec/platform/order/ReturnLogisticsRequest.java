package com.ec.platform.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReturnLogisticsRequest(
        @NotBlank(message = "物流公司不能为空")
        @Size(max = 50, message = "物流公司最多 50 个字符")
        String logisticsCompany,

        @NotBlank(message = "物流单号不能为空")
        @Size(max = 50, message = "物流单号最多 50 个字符")
        String logisticsNo
) {
}
