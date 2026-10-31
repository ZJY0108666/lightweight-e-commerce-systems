package com.ec.platform.admin;

public record AdminTopProductDto(
        String title,
        long quantity,
        long revenueCents
) {
}
