package com.example.smartfridge.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * @param newOwnerId user ID of the member who becomes the owner (see {@code GET /api/v1/fridge/members})
 */
public record TransferOwnershipRequest(@NotNull @Positive Long newOwnerId) {}
