package com.ec.platform.prep;

import java.math.BigDecimal;

public record PurchaseLineDto(
        String name,
        String unit,
        BigDecimal quantity
) {
}
