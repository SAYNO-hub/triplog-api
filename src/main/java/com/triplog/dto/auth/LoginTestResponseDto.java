package com.triplog.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "테스트용 로그인 응답 바디(JWE 액세스 토큰 포함)")
public class LoginTestResponseDto {

    @Schema(description = "JWE 액세스 토큰", example = "eyJlbmMiOiJBMjU2R0NNIiwiYWxnIjoiZGlyIn0....")
    private final String accessToken;

    @Schema(description = "사용자 정보")
    private final LoginResponseDto user;
}