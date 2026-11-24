package com.example.smartfridge.security;

import com.example.smartfridge.config.SecurityProperties;
import com.example.smartfridge.exceptions.RateLimitExceededException;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimiterTests {

    private final RateLimiter rateLimiter = new RateLimiter(new SecurityProperties(
            new SecurityProperties.Jwt("unused", "smartfridge", Duration.ofMinutes(15), Duration.ofDays(14)),
            new SecurityProperties.Cors(List.of("http://localhost:3000")),
            new SecurityProperties.RateLimit(3, Duration.ofMinutes(2)),
            DataSize.ofKilobytes(256)));

    @Test
    void allowsAttemptsUpToTheLimitThenRejectsWithRetryAfter() {
        for (int attempt = 0; attempt < 3; attempt++) {
            assertDoesNotThrow(() -> rateLimiter.check("client-a"));
        }

        RateLimitExceededException exception =
                assertThrows(RateLimitExceededException.class, () -> rateLimiter.check("client-a"));

        assertEquals(120, exception.getRetryAfterSeconds());
    }

    @Test
    void keysAreCountedIndependently() {
        for (int attempt = 0; attempt < 3; attempt++) {
            rateLimiter.check("client-a");
        }

        assertThrows(RateLimitExceededException.class, () -> rateLimiter.check("client-a"));
        assertDoesNotThrow(() -> rateLimiter.check("client-b"));
    }
}
