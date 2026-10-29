package com.ec.platform.catalog;

public record MerchantSkuDto(
        Long id,
        String name,
        long priceCents,
        int stock,
        boolean active
) {
    public static MerchantSkuDto from(Sku sku) {
        return new MerchantSkuDto(sku.getId(), sku.getName(), sku.getPriceCents(),
                sku.getStock(), sku.isActive());
    }
}
