package com.legaldms.dmsbackend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    @Test
    void allowsUpToLimitThenBlocksWithRetryAfter() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        Duration window = Duration.ofSeconds(30);

        assertTrue(limiter.tryConsume("login:ip:1.2.3.4", 3, window).allowed());
        assertTrue(limiter.tryConsume("login:ip:1.2.3.4", 3, window).allowed());
        assertTrue(limiter.tryConsume("login:ip:1.2.3.4", 3, window).allowed());

        RateLimiter.RateLimitResult blocked = limiter.tryConsume("login:ip:1.2.3.4", 3, window);
        assertFalse(blocked.allowed());
        assertTrue(blocked.retryAfterSeconds() >= 1);

        // Separate key is unaffected
        RateLimiter.RateLimitResult other = limiter.tryConsume("login:ip:5.6.7.8", 3, window);
        assertTrue(other.allowed());
        assertEquals(0, other.retryAfterSeconds());
    }
}
