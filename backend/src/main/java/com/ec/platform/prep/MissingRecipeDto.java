package com.ec.platform.prep;

public record MissingRecipeDto(
        Long spuId,
        String title,
        int totalPortions
) {
}
