package com.example.smartfridge.dtos;

import com.example.smartfridge.enums.ExpiryStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ItemRecordDto {
    // Server-owned: returned in responses, ignored in request bodies.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    @NotBlank
    @Size(max = FieldLimits.NAME)
    private String name;

    @Size(max = FieldLimits.DESCRIPTION)
    private String description;

    @NotNull
    @Positive
    @Max(FieldLimits.MAX_QUANTITY)
    private Integer quantity;

    @Size(max = FieldLimits.CATEGORY)
    private String category;

    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal price;

    private LocalDate expirationDate;
    private LocalDate buyingDate;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long fridgeId;
    /** Computed against today's date in the fridge's time zone; absent when the item has no expiration date. */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private ExpiryStatus expiryStatus;
    /** Optimistic-locking version: returned on reads and required on updates. */
    private Long version;

    @JsonIgnore
    @AssertTrue(message = "expirationDate must not be before buyingDate")
    public boolean isExpirationDateValid() {
        return expirationDate == null || buyingDate == null || !expirationDate.isBefore(buyingDate);
    }
}
