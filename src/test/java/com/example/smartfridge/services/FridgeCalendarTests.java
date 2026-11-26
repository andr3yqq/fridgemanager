package com.example.smartfridge.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.example.smartfridge.config.AppProperties;
import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.enums.ExpiryStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FridgeCalendarTests {

    // 22:30 UTC on 20 September: still the 20th in UTC and New York, already the 21st in Vilnius.
    private static final Instant NOW = Instant.parse("2026-09-20T22:30:00Z");

    private final FridgeCalendar calendar = new FridgeCalendar(
            Clock.fixed(NOW, ZoneOffset.UTC),
            new AppProperties(
                    new AppProperties.Invites(Duration.ofDays(7)),
                    new AppProperties.Fridge(ZoneId.of("Europe/Vilnius")),
                    new AppProperties.Items(3)));

    private static Fridge fridgeIn(String timeZone) {
        Fridge fridge = new Fridge();
        fridge.setTimeZone(timeZone);
        return fridge;
    }

    @ParameterizedTest
    @CsvSource({
        "Europe/Vilnius, 2026-09-21",
        "UTC, 2026-09-20",
        "America/New_York, 2026-09-20",
        "Pacific/Auckland, 2026-09-21"
    })
    void todayIsTheDateInTheFridgesOwnTimeZone(String timeZone, LocalDate expected) {
        assertEquals(expected, calendar.today(fridgeIn(timeZone)));
    }

    @ParameterizedTest
    @CsvSource({
        "2026-09-20, EXPIRED",
        "2026-09-21, EXPIRING_SOON",
        "2026-09-24, EXPIRING_SOON",
        "2026-09-25, FRESH",
    })
    void expiryStatusIsComputedAgainstTodayInTheFridgeZone(LocalDate expirationDate, ExpiryStatus expected) {
        assertEquals(expected, calendar.expiryStatus(expirationDate, fridgeIn("Europe/Vilnius")));
    }

    @Test
    void sameDateCanBeExpiredInOneZoneAndNotInAnother() {
        LocalDate expirationDate = LocalDate.of(2026, 9, 20);

        assertEquals(ExpiryStatus.EXPIRED, calendar.expiryStatus(expirationDate, fridgeIn("Europe/Vilnius")));
        assertEquals(ExpiryStatus.EXPIRING_SOON, calendar.expiryStatus(expirationDate, fridgeIn("America/New_York")));
    }

    @Test
    void itemWithoutExpirationDateHasNoStatus() {
        assertNull(calendar.expiryStatus(null, fridgeIn("Europe/Vilnius")));
    }
}
