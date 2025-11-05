package com.triplog.dto.auth;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserResponseDto {
    private Long id;
    private String email;
    private String nickname;
    private String provider;
    private String createdAt;
    private String updatedAt;
}
