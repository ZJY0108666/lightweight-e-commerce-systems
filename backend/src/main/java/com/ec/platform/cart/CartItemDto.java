package com.ec.platform.cart;

public record CartItemDto(
        Long id,
        Long skuId,
        Long spuId,
        Long shopId,
        String shopName,
        boolean shopActive,
        String spuTitle,
        String skuName,
        String mainImage,
        long priceCents,
        int quantity,
        int stock,
        boolean valid,
        String invalidReason,
        long subtotalCents,
        int calories
) {
}
