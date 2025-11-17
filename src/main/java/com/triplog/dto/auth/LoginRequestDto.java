package com.triplog.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "로그인 요청 바디")
public class LoginRequestDto {

    @Email
    @NotBlank
    @Schema(description = "가입한 이메일", example = "user@gmail.com")
    private String email;

    @NotBlank
    @Schema(description = "비밀번호", example = "P@ssw0rd!123")
    private String password;
}
