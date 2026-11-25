package com.example.smartfridge.dtos;

import jakarta.validation.constraints.NotNull;

public record PurchaseRequest(@NotNull Boolean purchased) {
}
