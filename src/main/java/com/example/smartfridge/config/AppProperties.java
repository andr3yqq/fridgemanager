package com.example.smartfridge.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.time.ZoneId;

/** Domain settings, bound from {@code app.*} and validated at startup. */
@ConfigurationProperties(prefix = "app")
@Validated
public record AppProperties(@Valid @NotNull Invites invites, @Valid @NotNull Fridge fridge,
                            @Valid @NotNull Items items) {

    /**
     * @param ttl how long an invitation can be accepted after it was sent
     */
    public record Invites(@NotNull Duration ttl) {
    }

    /**
     * @param defaultTimeZone time zone of a new fridge when its owner does not choose one
     */
    public record Fridge(@NotNull ZoneId defaultTimeZone) {
    }

    /**
     * @param expiringSoonDays an item counts as "expiring soon" when it expires within this many days
     */
    public record Items(@Min(0) @Max(365) int expiringSoonDays) {
    }
}
