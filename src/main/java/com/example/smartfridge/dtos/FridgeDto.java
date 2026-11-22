package com.example.smartfridge.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter

public class FridgeDto {
    private Long id;
    private String name;
    private Long ownerId;
    private String timeZone;
    private Long version;
}
