package com.ec.platform.auth;

import com.ec.platform.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
public class LoginAttemptService {

    private final int maxFailures;
    private final long lockMillis;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(@Value("${ec.auth.max-login-failures:5}") int maxFailures,
                               @Value("${ec.auth.lock-minutes:5}") long lockMinutes) {
        this.maxFailures = Math.max(1, maxFailures);
        this.lockMillis = TimeUnit.MINUTES.toMillis(Math.max(1, lockMinutes));
    }

    public void assertNotLocked(String username) {
        Attempt attempt = attempts.get(key(username));
        if (attempt == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (attempt.lockedUntil > now) {
            long minutes = Math.max(1, TimeUnit.MILLISECONDS.toMinutes(attempt.lockedUntil - now + 59_999));
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请 " + minutes + " 分钟后再试");
        }
        if (attempt.lockedUntil > 0) {
            attempts.remove(key(username));
        }
    }

    public boolean recordFailure(String username) {
        long now = System.currentTimeMillis();
        Attempt attempt = attempts.compute(key(username), (key, current) -> {
            Attempt next = current == null ? new Attempt() : current;
            if (next.lockedUntil > 0 && next.lockedUntil <= now) {
                next.count = 0;
                next.lockedUntil = 0;
            }
            next.count++;
            if (next.count >= maxFailures) {
                next.lockedUntil = now + lockMillis;
            }
            return next;
        });
        return attempt.lockedUntil > now;
    }

    public void reset(String username) {
        attempts.remove(key(username));
    }

    private String key(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }

    private static final class Attempt {
        private int count;
        private long lockedUntil;
    }
}
