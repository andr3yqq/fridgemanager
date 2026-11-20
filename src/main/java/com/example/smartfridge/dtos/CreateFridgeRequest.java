package com.example.smartfridge.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateFridgeRequest(@NotBlank @Size(max = FieldLimits.NAME) String name) {
}
