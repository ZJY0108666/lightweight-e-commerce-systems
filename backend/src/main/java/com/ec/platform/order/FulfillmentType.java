package com.ec.platform.order;

public enum FulfillmentType {
    DELIVERY("配送"),
    PICKUP("到店自提");

    private final String label;

    FulfillmentType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
