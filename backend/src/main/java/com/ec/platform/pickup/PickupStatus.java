package com.ec.platform.pickup;

public enum PickupStatus {
    READY("待取餐"),
    PICKED_UP("已取餐");

    private final String label;

    PickupStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
