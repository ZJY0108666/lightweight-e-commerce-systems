package com.ec.platform.prep;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record SavePurchaseRequest(
        @NotNull(message = "日期不能为空")
        LocalDate date,

        @NotNull(message = "采购清单不能为空")
        @Size(max = 100, message = "采购单最多 100 条原料")
        @Valid
        List<PurchaseItem> items,

        @Size(max = 200, message = "备注最多 200 个字符")
        String note
) {
}
