package com.example.smartfridge.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Security settings, bound from {@code app.security.*} and validated at startup.
 *
 * @param maxRequestSize largest request body the API accepts
 */
@ConfigurationProperties(prefix = "app.security")
@Validated
public record SecurityProperties(
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Cors cors,
        @Valid @NotNull RateLimit rateLimit,
        @NotNull DataSize maxRequestSize) {

    /**
     * @param secret          Base64-encoded HMAC key of at least 256 bits; comes from the environment only
     * @param issuer          value of the {@code iss} claim, required on every token
     * @param accessTokenTtl  lifetime of an access token; short, because access tokens cannot be revoked one by one
     * @param refreshTokenTtl lifetime of a refresh token, which is stored server-side and can be revoked
     */
    public record Jwt(
            @NotBlank String secret,
            @NotBlank String issuer,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl) {}

    /**
     * @param allowedOrigins exact origins allowed to call the API from a browser; never a wildcard
     */
    public record Cors(@NotEmpty List<@NotBlank String> allowedOrigins) {}

    /**
     * @param maxAttempts how many login, registration or refresh calls one client address, and how many login
     *                    attempts one username, may make per window
     * @param window      length of the counting window
     */
    public record RateLimit(
            @Min(1) int maxAttempts, @NotNull Duration window) {}
}
