package com.example.smartfridge.dtos;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class InvitesResponseDto {
    private Long id;
    private String username;
    private String fridgeName;
    private Instant expiresAt;
}
