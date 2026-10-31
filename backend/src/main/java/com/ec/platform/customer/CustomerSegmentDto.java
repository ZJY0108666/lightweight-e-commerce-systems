package com.ec.platform.customer;

import java.time.LocalDateTime;

public record CustomerSegmentDto(
        Long userId,
        String nickname,
        String phone,
        long orderCount,
        long totalSpentCents,
        LocalDateTime lastOrderAt,
        long daysSinceLastOrder,
        String segment,
        String segmentLabel
) {
}
