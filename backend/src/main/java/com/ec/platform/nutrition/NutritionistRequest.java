package com.ec.platform.nutrition;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record NutritionistRequest(
        @NotNull(message = "请选择店铺") Long shopId,
        @Size(max = 200, message = "问题最多 200 字") String question,
        @Size(max = 50, message = "排除菜品过多") List<Long> excludeSpuIds
) {
    public NutritionistRequest(Long shopId, String question) {
        this(shopId, question, null);
    }
}
