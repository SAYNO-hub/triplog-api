package com.triplog.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "로그인 응답 바디(JWE 액세스 토큰 포함)")
public class LoginResponseDto {

    @Schema(description = "JWE 액세스 토큰", example = "eyJlbmMiOiJBMjU2R0NNIiwiYWxnIjoiZGlyIn0....")
    private String accessToken;

    @Schema(description = "토큰 타입", example = "Bearer")
    private String tokenType;

    @Schema(description = "사용자 PK", example = "1")
    private Long id;

    @Schema(description = "사용자 이메일", example = "user@gmail.com")
    private String email;

    @Schema(description = "사용자 닉네임", example = "구름이")
    private String nickname;

    @Schema(description = "가입 공급자", example = "local")
    private String provider;
}
