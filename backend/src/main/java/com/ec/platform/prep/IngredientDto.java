package com.ec.platform.prep;

import java.math.BigDecimal;

public record IngredientDto(
        Long id,
        String name,
        BigDecimal quantityPerPortion,
        String unit,
        int sortOrder
) {
}
