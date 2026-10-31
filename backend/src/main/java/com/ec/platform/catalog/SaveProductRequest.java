package com.ec.platform.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaveProductRequest(
        @NotBlank(message = "商品标题不能为空")
        @Size(max = 100, message = "商品标题最多 100 字") String title,
        @Size(max = 200, message = "副标题最多 200 字") String subtitle,
        @Size(max = 2000, message = "商品介绍最多 2000 字") String description,
        @NotNull(message = "商品分类不能为空") Long categoryId,
        @NotBlank(message = "商品主图不能为空")
        @Size(max = 300, message = "主图地址最多 300 字") String mainImage,
        Integer calories,
        Integer proteinGrams,
        Integer carbsGrams,
        Integer fatGrams,
        @Size(max = 200, message = "过敏原最多 200 字") String allergens,
        @Size(max = 200, message = "饮食标签最多 200 字") String dietTags,
        @Size(max = 200, message = "目标标签最多 200 字") String goalTags,
        String status,
        @NotEmpty(message = "至少需要一个 SKU")
        @Valid List<SaveSkuRequest> skus
) {
}
