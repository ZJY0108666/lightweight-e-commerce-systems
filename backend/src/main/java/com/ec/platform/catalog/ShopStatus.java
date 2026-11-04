package com.ec.platform.catalog;

public enum ShopStatus {

    ACTIVE("营业中"),
    DISABLED("已停用");

    private final String label;

    ShopStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
