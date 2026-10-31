package com.ec.platform.subscription;

public enum SubscriptionStatus {
    ACTIVE("生效中"),
    PAUSED("已暂停"),
    CANCELLED("已取消");

    private final String label;

    SubscriptionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
