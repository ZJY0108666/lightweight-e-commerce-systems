package com.ec.platform.order;

public record OrderItemDto(
        Long spuId,
        Long skuId,
        String spuTitle,
        String skuName,
        String mainImage,
        long priceCents,
        int quantity,
        long subtotalCents
) {
}
