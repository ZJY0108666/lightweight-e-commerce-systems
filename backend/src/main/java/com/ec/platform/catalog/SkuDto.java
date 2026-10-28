package com.ec.platform.catalog;

public record SkuDto(Long id, String name, long priceCents, int stock) {

    public static SkuDto from(Sku sku) {
        return new SkuDto(sku.getId(), sku.getName(), sku.getPriceCents(), sku.getStock());
    }
}
