package com.example.smartfridge.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AuthResponseDto {
    private Long id;
    private String username;
    private String email;
    private String role;
    private Long fridgeId;
    /** Short-lived JWT, sent as {@code Authorization: Bearer <accessToken>}. */
    private String accessToken;
    /** Seconds until the access token expires. */
    private Long expiresIn;
    /** Single-use token for {@code POST /auth/refresh}; a new one is returned on every use. */
    private String refreshToken;

    public AuthResponseDto(UserResponseDto userResponseDto, String accessToken) {
        this.id = userResponseDto.id();
        this.username = userResponseDto.username();
        this.email = userResponseDto.email();
        this.role = userResponseDto.role();
        this.fridgeId = userResponseDto.fridgeId();
        this.accessToken = accessToken;
    }
}
