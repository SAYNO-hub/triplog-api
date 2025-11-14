package com.triplog.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "비밀번호 재설정 메일 발송 요청 바디")
public class PasswordResetLinkRequestDto {

    @Email
    @NotBlank
    @Schema(description = "비밀번호를 재설정할 계정 이메일", example = "user@example.com")
    private String email;

    @Schema(description = "성공 후 이동할 프론트엔드 경로", example = "/reset-password", nullable = true)
    private String redirect;
}