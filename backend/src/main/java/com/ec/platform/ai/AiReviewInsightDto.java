package com.ec.platform.ai;

import java.time.LocalDateTime;

public record AiReviewInsightDto(
        Long id,
        String spuTitle,
        int rating,
        String content,
        LocalDateTime createdAt
) {
}
