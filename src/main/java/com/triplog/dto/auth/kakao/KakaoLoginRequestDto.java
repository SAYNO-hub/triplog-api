package com.triplog.dto.auth.kakao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "카카오 로그인 요청 바디 (프론트에서 authorization code 전달)")
public class KakaoLoginRequestDto {

    @NotBlank
    @Schema(description = "카카오에서 받은 authorization code", example = "xYzAbc123...")
    private String authorizationCode;

    @Schema(
            description = "카카오 로그인 시 사용한 redirect_uri (옵션). " +
                    "백엔드에서 설정값을 사용할 경우 생략 가능",
            example = "http://localhost:3000/auth/kakao/callback"
    )
    private String redirectUri;
}