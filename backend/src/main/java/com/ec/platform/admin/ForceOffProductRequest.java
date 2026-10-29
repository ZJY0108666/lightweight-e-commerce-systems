package com.ec.platform.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForceOffProductRequest(
        @NotBlank(message = "操作原因不能为空")
        @Size(max = 300, message = "操作原因最多 300 字") String reason
) {
}
