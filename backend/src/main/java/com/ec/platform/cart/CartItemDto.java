package com.ec.platform.cart;

public record CartItemDto(
        Long id,
        Long skuId,
        Long spuId,
        String spuTitle,
        String skuName,
        String mainImage,
        long priceCents,
        int quantity,
        int stock,
        boolean valid,
        String invalidReason,
        long subtotalCents
) {
}
