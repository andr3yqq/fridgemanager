package com.example.smartfridge.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class GroceryItemDto {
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

    private boolean purchased;
    /** Optimistic-locking version: returned on reads and required on updates. */
    private Long version;
}
