package com.ec.platform.prep;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaveIngredientsRequest(
        @NotNull(message = "配方列表不能为空")
        @Size(max = 50, message = "一个商品最多 50 条原料")
        @Valid
        List<IngredientItem> items
) {
}
