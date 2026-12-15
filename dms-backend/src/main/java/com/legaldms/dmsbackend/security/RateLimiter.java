package com.legaldms.dmsbackend.security;

import java.time.Duration;

public interface RateLimiter {

    RateLimitResult tryConsume(String key, int maxRequests, Duration window);

    record RateLimitResult(boolean allowed, long retryAfterSeconds) {
    }
}
