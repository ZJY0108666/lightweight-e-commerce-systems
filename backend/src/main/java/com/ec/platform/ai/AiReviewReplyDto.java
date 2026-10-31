package com.ec.platform.ai;

public record AiReviewReplyDto(
        Long reviewId,
        String draft,
        boolean aiPolished
) {
}
