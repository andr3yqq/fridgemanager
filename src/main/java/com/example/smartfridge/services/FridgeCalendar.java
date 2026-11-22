package com.example.smartfridge.services;

import com.example.smartfridge.config.AppProperties;
import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.enums.ExpiryStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Date logic of a fridge. "Today" is the calendar date in the fridge's own time zone (chosen by its owner),
 * never the server's, and always derived from the application {@link Clock} so tests can fix the date.
 */
@Component
@RequiredArgsConstructor
public class FridgeCalendar {

    private final Clock clock;
    private final AppProperties appProperties;

    public LocalDate today(Fridge fridge) {
        return LocalDate.now(clock.withZone(ZoneId.of(fridge.getTimeZone())));
    }

    /** @return the status of an item with this expiration date, or {@code null} when it has none */
    public ExpiryStatus expiryStatus(LocalDate expirationDate, Fridge fridge) {
        if (expirationDate == null) {
            return null;
        }
        LocalDate today = today(fridge);
        if (expirationDate.isBefore(today)) {
            return ExpiryStatus.EXPIRED;
        }
        if (!expirationDate.isAfter(today.plusDays(appProperties.items().expiringSoonDays()))) {
            return ExpiryStatus.EXPIRING_SOON;
        }
        return ExpiryStatus.FRESH;
    }
}
