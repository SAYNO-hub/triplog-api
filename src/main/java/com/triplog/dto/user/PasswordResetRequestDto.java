package com.triplog.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class PasswordResetRequestDto {
    @Email
    @NotBlank
    private String email;
    private String redirect; // 옵션: 성공 후 프론트 이동 경로 (ex. "/password/reset")
}
