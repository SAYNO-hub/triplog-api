package com.triplog.dto.auth;

import com.triplog.domain.auth.model.AuthProvider;
import com.triplog.domain.user.model.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "로그인 응답 바디(JWE 액세스 토큰 포함)")
public class LoginResponseDto {

    @Schema(description = "사용자 PK", example = "1")
    private final long id;          // id는 항상 존재 → primitive 사용

    @Schema(description = "사용자 이메일", example = "user@gmail.com")
    private final String email;

    @Schema(description = "사용자 닉네임", example = "구름이")
    private final String nickname;

    @Schema(description = "가입 공급자 (LOCAL / KAKAO / GOOGLE 등)", example = "LOCAL")
    private final AuthProvider provider;

    public static LoginResponseDto from(User user) {
        return new LoginResponseDto(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getProvider()
        );
    }
}
