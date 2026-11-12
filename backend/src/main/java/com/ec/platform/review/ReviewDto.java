package com.ec.platform.review;

import java.time.LocalDateTime;
import java.util.List;

public record ReviewDto(
        Long id,
        Long orderItemId,
        String orderNo,
        Long spuId,
        String spuTitle,
        String skuName,
        String mainImage,
        String reviewerNickname,
        int rating,
        String content,
        List<String> images,
        boolean hidden,
        String hiddenReason,
        LocalDateTime createdAt,
        ReviewReplyDto reply,
        boolean reportedByMe,
        boolean canReport,
        String myReportStatus,
        String myReportStatusLabel,
        long pendingReportCount,
        Long shopId,
        String shopName
) {
}
