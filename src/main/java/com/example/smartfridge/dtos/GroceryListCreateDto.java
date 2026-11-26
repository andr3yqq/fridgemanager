package com.example.smartfridge.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class GroceryListCreateDto {
    @NotBlank
    @Size(max = FieldLimits.NAME)
    private String name;

    @Size(max = FieldLimits.DESCRIPTION)
    private String description;
}
