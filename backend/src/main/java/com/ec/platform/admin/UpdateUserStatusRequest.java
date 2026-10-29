package com.ec.platform.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUserStatusRequest(
        @NotBlank(message = "账号状态不能为空") String status,
        @NotBlank(message = "操作原因不能为空")
        @Size(max = 200, message = "操作原因最多 200 字") String reason
) {
}
