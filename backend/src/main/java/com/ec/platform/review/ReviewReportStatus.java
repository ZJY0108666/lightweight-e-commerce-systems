package com.ec.platform.review;

public enum ReviewReportStatus {
    PENDING("待处理"),
    HIDDEN("已隐藏评价"),
    REJECTED("已驳回");

    private final String label;

    ReviewReportStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
