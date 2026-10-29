package com.ec.platform.review;

import java.time.LocalDateTime;

public record ReviewReplyDto(
        Long id,
        String content,
        LocalDateTime createdAt
) {
    public static ReviewReplyDto from(ReviewReply reply) {
        return new ReviewReplyDto(reply.getId(), reply.getContent(), reply.getCreatedAt());
    }
}
