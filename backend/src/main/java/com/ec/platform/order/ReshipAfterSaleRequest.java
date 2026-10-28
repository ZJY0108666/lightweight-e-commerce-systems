package com.ec.platform.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReshipAfterSaleRequest(
        @NotNull(message = "请选择换出 SKU") Long exchangeSkuId,

        @Min(value = 1, message = "补发数量至少为 1")
        @Max(value = 99, message = "补发数量最多 99")
        int quantity,

        @NotBlank(message = "物流公司不能为空")
        @Size(max = 50, message = "物流公司最多 50 个字符")
        String logisticsCompany,

        @NotBlank(message = "物流单号不能为空")
        @Size(max = 50, message = "物流单号最多 50 个字符")
        String logisticsNo
) {
}
