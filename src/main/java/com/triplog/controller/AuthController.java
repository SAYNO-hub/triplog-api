package com.triplog.controller;

import com.triplog.dto.auth.LoginRequestDto;
import com.triplog.dto.auth.LoginResponseDto;
import com.triplog.dto.auth.SignupRequestDto;
import com.triplog.dto.auth.SignupResponseDto;
import com.triplog.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // 회원가입: 201 Created + 바디
    @PostMapping("/signup")
    public ResponseEntity<SignupResponseDto> signup(@Valid @RequestBody SignupRequestDto request) {
        SignupResponseDto body = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    // 로그인(쿠키 발급 + 바디도 반환)
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto request,
                                      HttpServletResponse response) {
        LoginResponseDto body = authService.login(request, response);
        return ResponseEntity.ok(body);
    }

    // 로그아웃: 204 (쿠키 제거)
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        authService.logout(response);
        return ResponseEntity.noContent().build();
    }

    // Postman / 앱용: Bearer 토큰으로 로그인 (테스트 목적)
    @PostMapping("/login-test")
    public ResponseEntity<LoginResponseDto> loginForTesting(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.login(request, response));
    }

}
