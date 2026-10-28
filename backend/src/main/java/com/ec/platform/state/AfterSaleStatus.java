package com.ec.platform.state;

public enum AfterSaleStatus {
    PENDING_MERCHANT_REVIEW("待商家审核"),
    PENDING_BUYER_RETURN("待买家退货"),
    PENDING_MERCHANT_RECEIPT("待商家收货"),
    PENDING_RESHIP("待商家补发"),
    REFUNDING("退款中"),
    COMPLETED("售后完成"),
    REJECTED("已拒绝"),
    CLOSED("已关闭");

    private final String label;

    AfterSaleStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
