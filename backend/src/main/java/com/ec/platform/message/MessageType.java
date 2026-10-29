package com.ec.platform.message;

public enum MessageType {
    ORDER("订单"),
    AFTER_SALE("售后"),
    REVIEW("评价"),
    REPORT("举报"),
    SYSTEM("系统");

    private final String label;

    MessageType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
