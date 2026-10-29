package com.ec.platform.catalog;

public record MerchantInventoryDto(
        Long skuId,
        Long spuId,
        String spuTitle,
        String skuName,
        long priceCents,
        int stock,
        boolean active,
        SpuStatus spuStatus,
        String spuStatusLabel,
        boolean soldOut
) {
    public static MerchantInventoryDto from(Sku sku) {
        return new MerchantInventoryDto(
                sku.getId(),
                sku.getSpu().getId(),
                sku.getSpu().getTitle(),
                sku.getName(),
                sku.getPriceCents(),
                sku.getStock(),
                sku.isActive(),
                sku.getSpu().getStatus(),
                sku.getSpu().getStatus().getLabel(),
                sku.isActive() && sku.getStock() <= 0
        );
    }
}
