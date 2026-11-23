package com.example.smartfridge.security;

import com.example.smartfridge.config.SecurityProperties;
import com.example.smartfridge.exceptions.RateLimitExceededException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window attempt counter used to slow down password guessing. Counters live in this instance's memory:
 * with several instances the effective limit is multiplied by their number, which still bounds an attacker.
 */
@Component
public class RateLimiter {

    private static final int MAX_TRACKED_KEYS = 100_000;

    private final int maxAttempts;
    private final long windowSeconds;
    private final Cache<String, AtomicInteger> attempts;

    public RateLimiter(SecurityProperties securityProperties) {
        SecurityProperties.RateLimit rateLimit = securityProperties.rateLimit();
        this.maxAttempts = rateLimit.maxAttempts();
        this.windowSeconds = rateLimit.window().toSeconds();
        this.attempts = Caffeine.newBuilder()
                .expireAfterWrite(rateLimit.window())
                .maximumSize(MAX_TRACKED_KEYS)
                .build();
    }

    /**
     * Counts one attempt for the key.
     *
     * @throws RateLimitExceededException when the key has used up its attempts for the current window
     */
    public void check(String key) {
        AtomicInteger counter = attempts.get(key, ignored -> new AtomicInteger());
        if (counter.incrementAndGet() > maxAttempts) {
            throw new RateLimitExceededException(windowSeconds);
        }
    }
}
