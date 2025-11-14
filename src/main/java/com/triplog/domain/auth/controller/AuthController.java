package com.triplog.domain.auth.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.auth.api.AuthApi;
import com.triplog.domain.auth.service.AuthService;
import com.triplog.domain.auth.service.KakaoAuthService;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.auth.*;
import com.triplog.dto.auth.kakao.KakaoLoginRequestDto;
import com.triplog.dto.email.EmailVerificationConfirmRequestDto;
import com.triplog.dto.email.EmailVerificationResendRequestDto;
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
public class AuthController implements AuthApi {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;
    private final KakaoAuthService kakaoAuthService;

    @Override
    @PostMapping("/signup")
    public ResponseEntity<SignupResponseDto> signup(
            @Valid @RequestBody SignupRequestDto request,
            HttpServletRequest httpRequest
    ) {
        SignupResponseDto response = authService.signup(request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Override
    @PostMapping("/email/resend")
    public ResponseEntity<Void> resendVerifyLink(
            @RequestBody EmailVerificationResendRequestDto request,
            HttpServletRequest httpRequest
    ) {
        userRepository.findByEmail(request.getEmail()).ifPresent(user -> {
            if (!user.isEmailVerified()) {
                String baseUrl = frontendUrlResolver.resolve(httpRequest);
                magicLinkService.sendSignupVerifyLink(user.getEmail(), baseUrl);
            }
        });
        return ResponseEntity.accepted().build();
    }

    @Override
    @PostMapping("/email/verify")
    public ResponseEntity<Map<String, Object>> confirmSignupByToken(
            @RequestBody EmailVerificationConfirmRequestDto request
    ) {
        magicLinkService.verifySignupTokenAndMarkUser(request.getToken());
        return ResponseEntity.ok(Map.of("message", "이메일 인증이 완료되었습니다."));
    }

    @Override
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletResponse httpResponse
    ) {
        LoginResponseDto response = authService.login(request, httpResponse);
        return ResponseEntity.ok(response);
    }

    @Override
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse httpResponse) {
        authService.logout(httpResponse);
        return ResponseEntity.noContent().build();
    }

    @Override
    @PostMapping("/social-login/kakao")
    public ResponseEntity<LoginResponseDto> kakaoLogin(
            @Valid @RequestBody KakaoLoginRequestDto request,
            HttpServletResponse httpResponse
    ) {
        LoginResponseDto response = kakaoAuthService.loginWithKakao(request, httpResponse);
        return ResponseEntity.ok(response);
    }

    @Override
    @PostMapping("/login-test")
    public ResponseEntity<LoginTestResponseDto> loginForTesting(
            @Valid @RequestBody LoginRequestDto request
    ) {
        LoginTestResponseDto response = authService.loginForTest(request);
        return ResponseEntity.ok(response);
    }
}
