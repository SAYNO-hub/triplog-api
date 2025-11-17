package com.triplog.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "비밀번호 재설정 확정 요청 바디")
public class PasswordResetCompleteRequestDto {

    @NotBlank
    @Schema(description = "메일에 포함된 재설정 토큰", example = "a3f8f9b2c9e84f8ab79f...")
    private String token;

    @NotBlank
    @Size(min = 8, max = 64)
    @Schema(description = "새로 설정할 비밀번호 (8~64자, 영문/숫자/특수문자 조합)", example = "P@ssw0rd!123")
    @Pattern(
            regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[!@#$%^&*()_+=\\-{}\\[\\]:;\"'<>,.?/]).{8,64}$",
            message = "비밀번호는 8~64자, 영문/숫자/특수문자를 모두 포함해야 합니다."
    )
    private String newPassword;
}
