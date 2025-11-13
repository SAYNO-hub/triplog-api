package com.triplog.controller;

import com.triplog.dto.auth.*;
import com.triplog.repository.UserRepository;
import com.triplog.service.AuthService;
import com.triplog.service.MagicLinkService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final MagicLinkService magicLinkService;

    /**
     * 회원가입 + 이메일 인증 링크 발송
     */
    @PostMapping("/signup")
    public ResponseEntity<SignupResponseDto> signup(
            @Valid @RequestBody SignupRequestDto request,
            HttpServletRequest httpReq
    ) {
        SignupResponseDto body = authService.signup(request, httpReq);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    /**
     * 이메일 인증 링크 재발송
     */
    @PostMapping("/email/resend")
    public ResponseEntity<Void> resendVerifyLink(
            @RequestBody EmailOnlyDto req,
            HttpServletRequest httpReq
    ) {
        userRepository.findByEmail(req.getEmail()).ifPresent(u -> {
            if (!u.isEmailVerified()) {
                String base = resolveBaseUrl(httpReq);
                magicLinkService.sendSignupVerifyLink(u.getEmail(), base);
            }
        });
        return ResponseEntity.accepted().build();
    }

    /**
     * 회원가입 이메일 인증 확정
     */
    @PostMapping("/email/verify")
    public ResponseEntity<Map<String, Object>> confirmSignupByToken(@RequestBody TokenOnlyDto req) {
        magicLinkService.verifySignupTokenAndMarkUser(req.getToken());
        return ResponseEntity.ok(Map.of("message", "이메일 인증이 완료되었습니다."));
    }

    /** 로그인 (쿠키 + 바디 둘 다 응답) */
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto request,
                                      HttpServletResponse response) {
        LoginResponseDto body = authService.login(request, response);
        return ResponseEntity.ok(body);
    }

    /** 로그아웃 (쿠키 제거) */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        authService.logout(response);
        return ResponseEntity.noContent().build();
    }

    /** Postman 전용: 쿠키 없이 토큰만 확인해보고 싶을 때 */
    @PostMapping("/login-test")
    public ResponseEntity<LoginResponseDto> loginForTesting(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.login(request, response));
    }

    // todo: 후에 리팩토링으로 한 파일로 합칠 예정

    /**
     * 개발 단계용: 프론트 URL 결정
     */
    private String resolveBaseUrl(HttpServletRequest req) {
        String host = req.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank()) ? host : "http://localhost:3000";
    }
}
