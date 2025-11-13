package com.triplog.dto.user;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class PasswordResetConfirmDto {
    @NotBlank
    private String token;
    @NotBlank
    private String newPassword;
}
