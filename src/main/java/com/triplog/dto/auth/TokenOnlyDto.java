package com.triplog.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class TokenOnlyDto {
    @NotBlank
    private String token;
}