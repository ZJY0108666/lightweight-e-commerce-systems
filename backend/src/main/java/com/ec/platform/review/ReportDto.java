package com.ec.platform.review;

import java.time.LocalDateTime;

public record ReportDto(
        Long id,
        Long reviewId,
        String spuTitle,
        String reviewContent,
        int rating,
        String reviewerNickname,
        String reporterNickname,
        String reason,
        ReviewReportStatus status,
        String statusLabel,
        String handledByName,
        String handleReason,
        LocalDateTime handledAt,
        LocalDateTime createdAt,
        boolean reviewHidden,
        String reviewHiddenReason
) {
}
