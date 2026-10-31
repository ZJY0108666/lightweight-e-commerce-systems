package com.ec.platform.audit;

import java.time.LocalDateTime;

public record LoginAuditDto(
        Long id,
        String username,
        Long userId,
        boolean success,
        String ip,
        String userAgent,
        String failureReason,
        LocalDateTime createdAt
) {
    public static LoginAuditDto from(LoginAudit audit) {
        return new LoginAuditDto(
                audit.getId(),
                audit.getUsername(),
                audit.getUserId(),
                audit.isSuccess(),
                audit.getIp(),
                audit.getUserAgent(),
                audit.getFailureReason(),
                audit.getCreatedAt()
        );
    }
}
