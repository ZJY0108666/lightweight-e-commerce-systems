package com.ec.platform.nutrition;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NutritionistRequest(
        @NotNull(message = "请选择店铺") Long shopId,
        @Size(max = 200, message = "问题最多 200 字") String question
) {
}
