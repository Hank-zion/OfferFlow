package com.offerflow.api.ai;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Small in-memory per-user sliding-window limiter. It protects a configured AI key from a
 * single account spamming the endpoint; multi-instance deployments should use a shared store
 * or an API gateway instead.
 */
@Component
public class AiRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final int limit;
    private final Map<Long, Deque<Long>> attempts = new ConcurrentHashMap<>();

    public AiRateLimiter(AiProperties properties) {
        this.limit = Math.max(1, properties.rateLimitPerMinute());
    }

    public void check(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> timestamps = attempts.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= now - WINDOW_MILLIS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                throw new AiRateLimitException();
            }
            timestamps.addLast(now);
        }
    }
}
