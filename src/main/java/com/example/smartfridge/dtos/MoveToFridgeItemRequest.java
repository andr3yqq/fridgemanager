package com.example.smartfridge.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One purchased grocery item to put into the fridge.
 *
 * @param groceryItemId the grocery list entry that was bought; it is reset to "not purchased" for reuse
 */
public record MoveToFridgeItemRequest(
        @NotNull @Positive Long groceryItemId,
        @NotBlank @Size(max = FieldLimits.NAME) String name,
        @Size(max = FieldLimits.DESCRIPTION) String description,
        @NotNull @Positive @Max(FieldLimits.MAX_QUANTITY) Integer quantity,
        @Size(max = FieldLimits.CATEGORY) String category,

        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2)
        BigDecimal price,

        LocalDate expirationDate) {}
