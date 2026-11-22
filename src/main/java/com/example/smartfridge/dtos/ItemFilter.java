package com.example.smartfridge.dtos;

import java.time.LocalDate;

/**
 * Optional filters for the fridge item list. A {@code null} field means "do not filter on this".
 *
 * @param category      exact category, case-insensitive
 * @param name          text the name must contain, case-insensitive
 * @param expiresBefore only items expiring on or before this date
 * @param expiresAfter  only items expiring on or after this date
 */
public record ItemFilter(String category, String name, LocalDate expiresBefore, LocalDate expiresAfter) {

    public static final ItemFilter NONE = new ItemFilter(null, null, null, null);

    public boolean isEmpty() {
        return isBlank(category) && isBlank(name) && expiresBefore == null && expiresAfter == null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
