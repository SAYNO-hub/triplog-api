package com.triplog.dto.email;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "이메일 인증 완료 요청")
public class EmailVerificationConfirmRequestDto {
    @NotBlank
    @Schema(description = "이메일 인증 토큰", example = "d0b35457f27e481493588d8a5e335a9e")
    private String token;
}