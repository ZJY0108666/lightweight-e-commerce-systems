package com.ec.platform.order;

public enum AfterSaleType {
    ONLY_REFUND("仅退款"),
    RETURN_REFUND("退货退款"),
    EXCHANGE("换货");

    private final String label;

    AfterSaleType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
