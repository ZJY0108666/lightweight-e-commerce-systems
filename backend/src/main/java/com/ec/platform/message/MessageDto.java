package com.ec.platform.message;

import java.time.LocalDateTime;

public record MessageDto(
        Long id,
        MessageType type,
        String typeLabel,
        String title,
        String content,
        String link,
        boolean read,
        LocalDateTime createdAt
) {
    public static MessageDto from(Message message) {
        return new MessageDto(
                message.getId(),
                message.getType(),
                message.getType().getLabel(),
                message.getTitle(),
                message.getContent(),
                message.getLink(),
                message.isRead(),
                message.getCreatedAt()
        );
    }
}
