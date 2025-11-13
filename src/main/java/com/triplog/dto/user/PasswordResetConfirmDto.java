package com.triplog.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
@Schema(description = "비밀번호 재설정 확정 요청 바디")
public class PasswordResetConfirmDto {

    @NotBlank
    @Schema(description = "메일에 포함된 재설정 토큰", example = "a3f8f9b2c9e84f8ab79f...")
    private String token;

    @NotBlank
    @Schema(description = "새로 설정할 비밀번호", example = "NewP@ssw0rd!")
    private String newPassword;
}
