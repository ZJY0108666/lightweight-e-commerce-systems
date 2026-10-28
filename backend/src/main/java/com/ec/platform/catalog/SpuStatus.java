package com.ec.platform.catalog;

public enum SpuStatus {
    ON_SALE("在售"),
    OFF_SALE("已下架"),
    FORCED_OFF("平台强制下架");

    private final String label;

    SpuStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
