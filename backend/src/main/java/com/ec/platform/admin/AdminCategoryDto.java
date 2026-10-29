package com.ec.platform.admin;

import com.ec.platform.catalog.Category;

public record AdminCategoryDto(
        Long id,
        String name,
        int sortOrder,
        boolean active,
        String statusLabel,
        long productCount
) {
    public static AdminCategoryDto from(Category category, long productCount) {
        return new AdminCategoryDto(
                category.getId(),
                category.getName(),
                category.getSortOrder(),
                category.isActive(),
                category.isActive() ? "启用" : "已停用",
                productCount
        );
    }
}
