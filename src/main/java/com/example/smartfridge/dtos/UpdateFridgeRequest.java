package com.example.smartfridge.dtos;

import com.example.smartfridge.validation.ValidTimeZone;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update of a fridge by its owner: a field that is {@code null} is left unchanged.
 *
 * @param version the version of the fridge the client last read
 */
public record UpdateFridgeRequest(
        @Size(max = FieldLimits.NAME) @Pattern(regexp = ".*\\S.*", message = "must not be blank")
        String name,

        @ValidTimeZone String timeZone,
        @NotNull Long version) {}
