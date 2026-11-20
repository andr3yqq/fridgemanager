package com.example.smartfridge.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Application settings, bound from {@code app.*} and validated at startup. */
@ConfigurationProperties(prefix = "app")
@Validated
public record AppProperties(@Valid @NotNull Invites invites) {

    /**
     * @param ttl how long an invitation can be accepted after it was sent
     */
    public record Invites(@NotNull Duration ttl) {
    }
}
