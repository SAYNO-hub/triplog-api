package com.triplog.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginResponseDto {
    private String accessToken;
    private String tokenType;    // "Bearer"
    private Long id;
    private String email;
    private String nickname;
    private String provider;
}
