package com.ec.platform.ai;

import com.ec.platform.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class AiRateLimiterTest {

    @Test
    void slidingWindowEnforcesPerUserLimitAndRecoversAfterMinute() {
        AiRateLimiter limiter = new AiRateLimiter(3);
        long base = 1_700_000_000_000L;

        limiter.checkLimit(1L, base);
        limiter.checkLimit(1L, base + 10_000);
        limiter.checkLimit(1L, base + 20_000);

        BusinessException blocked = assertThrows(BusinessException.class,
                () -> limiter.checkLimit(1L, base + 30_000));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getStatus());

        // Different user has independent quota
        assertDoesNotThrow(() -> limiter.checkLimit(2L, base + 30_000));

        // After 60 seconds from the first request, one slot frees up
        assertDoesNotThrow(() -> limiter.checkLimit(1L, base + TimeUnit.SECONDS.toMillis(61)));

        // Evict cleans up idle windows once all timestamps expire
        limiter.evictExpired(base + TimeUnit.MINUTES.toMillis(3));
        assertEquals(0, limiter.trackedUsers());
    }
}
