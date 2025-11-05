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
        var resp = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    // 로그인 (브라우저용: 쿠키 발급)
    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody LoginRequestDto request,
                                      HttpServletResponse response) {
        authService.login(request, response);
        return ResponseEntity.ok().build();
    }

    // 로그아웃 (쿠키 제거)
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
