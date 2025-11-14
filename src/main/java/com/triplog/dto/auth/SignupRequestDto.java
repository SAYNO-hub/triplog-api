package com.triplog.dto.auth;

import com.triplog.domain.auth.model.AuthProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "회원가입 요청 바디")
public class SignupRequestDto {

    @Email
    @NotBlank
    @Schema(description = "로그인에 사용할 이메일(아이디) : 실제 이메일이어야 함", example = "user@gmail.com")
    private String email;

    @Size(min = 8, max = 64)
    @Schema(description = "로그인 비밀번호", example = "P@ssw0rd!")
    private String password; // 로컬 가입만 비번 필요

    @NotBlank
    @Schema(description = "화면에 표시될 닉네임", example = "구름이")
    private String nickname;

    @NotBlank
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Schema(description = "가입 공급자 구분 (local / kakao 등)", example = "local", defaultValue = "local")
    private AuthProvider provider;
}
