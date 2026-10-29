package com.ec.platform.review;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReportReviewRequest(
        @NotBlank(message = "举报原因不能为空")
        @Size(max = 300, message = "举报原因最多 300 字") String reason
) {
}
