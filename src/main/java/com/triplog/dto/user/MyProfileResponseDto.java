package com.triplog.dto.user;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class MyProfileResponseDto {

    private Long id;
    private String email;
    private String nickname;
    private String provider;       // LOCAL, KAKAO 등
    private boolean emailVerified; // 이메일 인증 여부
    private LocalDateTime createdAt;
}