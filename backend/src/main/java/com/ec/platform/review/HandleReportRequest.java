package com.ec.platform.review;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HandleReportRequest(
        @NotBlank(message = "处理动作不能为空") String action,
        @NotBlank(message = "处理理由不能为空")
        @Size(max = 300, message = "处理理由最多 300 字") String reason
) {
}
