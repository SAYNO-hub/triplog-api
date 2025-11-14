package com.triplog.dto.email;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "이메일 인증 링크 재발송 요청")
public class EmailVerificationResendRequestDto {
    @Email
    @NotBlank
    @Schema(description = "인증 메일을 받을 이메일", example = "user@gmail.com")
    private String email;
}