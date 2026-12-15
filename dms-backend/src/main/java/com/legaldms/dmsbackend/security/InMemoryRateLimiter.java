package com.legaldms.dmsbackend.security;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryRateLimiter implements RateLimiter {

    private static final int MAX_ENTRIES = 10_000;

    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    @Override
    public RateLimitResult tryConsume(String key, int maxRequests, Duration window) {
        Instant now = Instant.now();
        if (counters.size() > MAX_ENTRIES) {
            counters.entrySet().removeIf(entry -> !entry.getValue().expiresAt.isAfter(now));
        }
        WindowCounter counter = counters.compute(key, (k, existing) -> {
            if (existing == null || !existing.expiresAt.isAfter(now)) {
                return new WindowCounter(now.plus(window), 1);
            }
            return new WindowCounter(existing.expiresAt, existing.count + 1);
        });
        if (counter.count <= maxRequests) {
            return new RateLimitResult(true, 0);
        }
        long retryAfter = Math.max(1, Duration.between(now, counter.expiresAt).getSeconds());
        return new RateLimitResult(false, retryAfter);
    }

    private record WindowCounter(Instant expiresAt, int count) {
    }
}
