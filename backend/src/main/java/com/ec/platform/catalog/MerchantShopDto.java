package com.ec.platform.catalog;

public record MerchantShopDto(
        Long id,
        String name,
        String intro,
        String contact,
        String returnAddress
) {
    public static MerchantShopDto from(Shop shop) {
        return new MerchantShopDto(shop.getId(), shop.getName(), shop.getIntro(),
                shop.getContact(), shop.getReturnAddress());
    }
}
