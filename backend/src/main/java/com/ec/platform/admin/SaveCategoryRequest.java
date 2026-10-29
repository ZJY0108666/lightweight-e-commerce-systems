package com.ec.platform.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveCategoryRequest(
        @NotBlank(message = "分类名称不能为空")
        @Size(max = 50, message = "分类名称最多 50 字") String name,
        @Min(value = 0, message = "排序值不能为负") Integer sortOrder,
        Boolean active
) {
}
