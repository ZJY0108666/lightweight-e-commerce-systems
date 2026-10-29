package com.ec.platform.stock;

public enum StockChangeSource {
    MANUAL("手工调整"),
    PRODUCT_CREATE("新建商品"),
    PRODUCT_EDIT("商品编辑"),
    ORDER_PAY("支付扣减"),
    AFTER_SALE_RESTORE("售后退款回补"),
    EXCHANGE_RESHIP("换货补发扣减");

    private final String label;

    StockChangeSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
