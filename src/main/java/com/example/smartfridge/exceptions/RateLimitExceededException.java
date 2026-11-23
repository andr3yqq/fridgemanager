package com.example.smartfridge.exceptions;

import lombok.Getter;

@Getter
public class RateLimitExceededException extends RuntimeException {
    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super("Too many attempts. Try again later");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
