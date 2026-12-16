package com.ec.platform.auth;

import com.ec.platform.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptServiceTest {

    @Test
    void evictExpiredRemovesIdleEntriesButKeepsLockedAndRecentOnes() {
        LoginAttemptService service = new LoginAttemptService(3, 5);
        long now = System.currentTimeMillis();

        service.recordFailure("stale_user");
        service.recordFailure("locked_user");
        service.recordFailure("locked_user");
        service.recordFailure("locked_user");
        assertThrows(BusinessException.class, () -> service.assertNotLocked("locked_user"));
        assertEquals(2, service.trackedCount());

        // 3 minutes later: locked_user is still locked (5 min), stale_user not yet 30 min idle
        service.evictExpired(now + TimeUnit.MINUTES.toMillis(3));
        assertEquals(2, service.trackedCount());

        // 31 minutes later: both lock expired and > 30 min idle -> both evicted
        service.evictExpired(now + TimeUnit.MINUTES.toMillis(31));
        assertEquals(0, service.trackedCount());
    }
}
