package com.example.smartfridge.dtos;

import com.example.smartfridge.validation.ValidTimeZone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param timeZone optional IANA time zone of the household; the configured default is used when omitted
 */
public record CreateFridgeRequest(@NotBlank @Size(max = FieldLimits.NAME) String name,
                                  @ValidTimeZone String timeZone) {
}
