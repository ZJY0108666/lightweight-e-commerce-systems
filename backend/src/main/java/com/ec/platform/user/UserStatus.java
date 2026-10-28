package com.ec.platform.user;

public enum UserStatus {
    ACTIVE("正常"),
    DISABLED("已禁用");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
