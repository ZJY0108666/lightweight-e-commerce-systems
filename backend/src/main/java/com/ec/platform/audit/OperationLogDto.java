package com.ec.platform.audit;

import java.time.LocalDateTime;

public record OperationLogDto(
        Long id,
        Long operatorId,
        String operatorName,
        String action,
        String actionLabel,
        String targetType,
        String targetId,
        String targetName,
        String reason,
        LocalDateTime createdAt
) {
    public static OperationLogDto from(OperationLog log) {
        return new OperationLogDto(
                log.getId(),
                log.getOperatorId(),
                log.getOperatorName(),
                log.getAction(),
                log.getActionLabel(),
                log.getTargetType(),
                log.getTargetId(),
                log.getTargetName(),
                log.getReason(),
                log.getCreatedAt()
        );
    }
}
