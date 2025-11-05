package com.triplog.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SignupRequestDto {
    @Email
    @NotBlank
    private String email;

    @Size(min = 4, max = 64) // 로컬 가입만 비번 필요
    private String password;

    @NotBlank
    private String nickname;

    @NotBlank
    private String provider = "local"; // 기본값 local
}
