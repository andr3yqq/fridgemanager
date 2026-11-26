package com.example.smartfridge.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * @param amount how many units to consume or restock
 */
public record QuantityChangeRequest(
        @NotNull @Positive @Max(FieldLimits.MAX_QUANTITY) Integer amount) {}
