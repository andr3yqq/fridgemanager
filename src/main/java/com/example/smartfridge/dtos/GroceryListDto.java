package com.example.smartfridge.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class GroceryListDto {
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    @NotBlank
    @Size(max = FieldLimits.NAME)
    private String name;

    @Size(max = FieldLimits.DESCRIPTION)
    private String description;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant createdAt;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long fridgeId;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long userId;
    /** Optimistic-locking version: returned on reads and required on updates. */
    private Long version;
}
