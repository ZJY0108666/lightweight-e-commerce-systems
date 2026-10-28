package com.ec.platform.catalog;

public record ShopDto(Long id, String name, String intro, String contact) {

    public static ShopDto from(Shop shop) {
        return new ShopDto(shop.getId(), shop.getName(), shop.getIntro(), shop.getContact());
    }
}
