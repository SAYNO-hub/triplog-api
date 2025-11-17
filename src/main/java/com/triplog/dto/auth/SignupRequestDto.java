package com.triplog.dto.auth;

import com.triplog.domain.auth.model.AuthProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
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

    @NotBlank
    @Size(min = 8, max = 64)
    @Schema(description = "비밀번호 (8~64자, 영문/숫자/특수문자 조합)", example = "P@ssw0rd!123")
    @Pattern(
            regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[!@#$%^&*()_+=\\-{}\\[\\]:;\"'<>,.?/]).{8,64}$",
            message = "비밀번호는 8~64자, 영문/숫자/특수문자를 모두 포함해야 합니다."
    )
    private String password; // 로컬 가입만 비번 필요

    @NotBlank
    @Schema(description = "화면에 표시될 닉네임", example = "구름이")
    private String nickname;

    @NotNull
    @Schema(
            description = "가입 공급자 구분 (LOCAL / KAKAO / GOOGLE 등)",
            example = "LOCAL",
            defaultValue = "LOCAL"
    )
    private AuthProvider provider;
}
