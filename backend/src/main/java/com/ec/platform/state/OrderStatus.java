package com.ec.platform.state;

public enum OrderStatus {
    PENDING_PAYMENT("待支付"),
    PENDING_SHIPMENT("待发货"),
    PENDING_RECEIPT("待收货"),
    COMPLETED("已完成"),
    AFTER_SALE("售后中"),
    REFUNDED("已退款"),
    CANCELLED("已取消");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
