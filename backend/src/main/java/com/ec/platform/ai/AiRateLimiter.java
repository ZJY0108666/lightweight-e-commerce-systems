package com.ec.platform.ai;

import com.ec.platform.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class AiRateLimiter {

    private static final long WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(1);
    private static final int CLEANUP_THRESHOLD = 1000;

    private final int maxRequestsPerMinute;
    private final Map<Long, Deque<Long>> windows = new ConcurrentHashMap<>();

    public AiRateLimiter(@Value("${ec.ai.rate-limit-per-minute:10}") int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = Math.max(1, maxRequestsPerMinute);
    }

    public void checkLimit(Long userId) {
        checkLimit(userId, System.currentTimeMillis());
    }

    public void checkLimit(Long userId, long nowMillis) {
        if (userId == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "未登录或会话已失效");
        }
        if (windows.size() > CLEANUP_THRESHOLD) {
            evictExpired(nowMillis);
        }
        Deque<Long> timestamps = windows.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = nowMillis - WINDOW_MILLIS;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequestsPerMinute) {
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "AI 请求过于频繁，请稍后再试");
            }
            timestamps.addLast(nowMillis);
        }
    }

    @Scheduled(fixedDelay = 300_000)
    public void evictExpiredScheduled() {
        evictExpired(System.currentTimeMillis());
    }

    public void evictExpired(long nowMillis) {
        long cutoff = nowMillis - WINDOW_MILLIS;
        windows.entrySet().removeIf(entry -> {
            Deque<Long> timestamps = entry.getValue();
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                    timestamps.pollFirst();
                }
                return timestamps.isEmpty();
            }
        });
    }

    int trackedUsers() {
        return windows.size();
    }
}
