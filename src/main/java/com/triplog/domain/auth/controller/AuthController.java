package com.triplog.domain.auth.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.auth.docs.AuthApiDocs;
import com.triplog.domain.auth.service.AuthService;
import com.triplog.domain.auth.service.KakaoAuthService;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.auth.*;
import com.triplog.dto.auth.kakao.KakaoLoginRequestDto;
import com.triplog.dto.email.EmailVerificationConfirmRequestDto;
import com.triplog.dto.email.EmailVerificationResendRequestDto;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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

/**
 * 인증(Auth) 관련 REST 컨트롤러
 * BasePath: /api/auth
 *
 * 담당 기능:
 * - 로컬 회원가입 / 로그인 / 로그아웃
 * - 이메일 인증 링크 재발송 / 인증 완료
 * - 카카오 소셜 로그인
 * - 로그인 테스트용 엔드포인트
 */
@RestController
@RequiredArgsConstructor
@AuthApiDocs.AuthTag
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;
    private final KakaoAuthService kakaoAuthService;

    /**
     * 회원가입 (로컬)
     * POST /api/auth/signup
     *
     * 설명:
     * - 이메일 / 비밀번호 / 닉네임으로 신규 로컬 계정을 생성한다.
     * - 이메일 중복 검사, 비밀번호 정책 검증이 포함되어 있다.
     * - 가입이 완료되면 해당 이메일로 "이메일 인증" 링크를 발송한다.
     *
     * 응답:
     * - 201 Created
     * - Body: SignupResponseDto (id, email, nickname, provider)
     */
    @AuthApiDocs.Signup
    @PostMapping("/signup")
    @SecurityRequirement(name = "")
    public ResponseEntity<SignupResponseDto> signup(
            @Valid @RequestBody SignupRequestDto request,
            HttpServletRequest httpRequest
    ) {
        SignupResponseDto response = authService.signup(request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 이메일 인증 링크 재발송
     * POST /api/auth/email/resend
     *
     * 설명:
     * - 이미 회원가입 되어 있지만 이메일 인증이 안 된 계정에 대해
     *   이메일 인증 링크를 다시 발송한다.
     * - 존재하지 않는 이메일이거나 이미 인증된 계정인 경우에도
     *   보안상의 이유로 항상 동일한 응답(202 Accepted)을 반환한다.
     *
     * 요청:
     * - Body: EmailVerificationResendRequestDto { "email": "user@gmail.com" }
     *
     * 응답:
     * - 202 Accepted (본문 없음)
     */
    @AuthApiDocs.ResendVerifyLink
    @PostMapping("/email/resend")
    @SecurityRequirement(name = "")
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

    /**
     * 이메일 인증 확정 (토큰 기반)
     * POST /api/auth/email/verify
     *
     * 설명:
     * - 이메일로 전달된 인증 토큰을 검증하고, 유효하다면
     *   해당 사용자의 emailVerified 플래그를 true 로 변경한다.
     * - 만료되었거나 이미 사용된 토큰일 경우 예외가 발생한다.
     *
     * 요청:
     * - Body: EmailVerificationConfirmRequestDto { "token": "..." }
     *
     * 응답:
     * - 200 OK
     * - Body: { "message": "이메일 인증이 완료되었습니다." }
     */
    @AuthApiDocs.ConfirmSignup
    @PostMapping("/email/verify")
    @SecurityRequirement(name = "")
    public ResponseEntity<Map<String, Object>> confirmSignupByToken(
            @RequestBody EmailVerificationConfirmRequestDto request
    ) {
        magicLinkService.verifySignupTokenAndMarkUser(request.getToken());
        return ResponseEntity.ok(Map.of("message", "이메일 인증이 완료되었습니다."));
    }

    /**
     * 로그인 (로컬)
     * POST /api/auth/login
     *
     * 설명:
     * - 이메일 / 비밀번호로 로그인한다.
     * - 비밀번호 검증과 이메일 인증 여부를 함께 체크한다.
     * - 성공 시 JWE 기반 access_token 을 쿠키에 세팅한다.
     *
     * 요청:
     * - Body: LoginRequestDto { "email": "...", "password": "..." }
     *
     * 응답:
     * - 200 OK
     * - Body: LoginResponseDto (사용자 기본 정보)
     * - Set-Cookie: access_token=...
     */
    @AuthApiDocs.Login
    @PostMapping("/login")
    @SecurityRequirement(name = "")
    public ResponseEntity<LoginResponseDto> login(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletResponse httpResponse
    ) {
        LoginResponseDto response = authService.login(request, httpResponse);
        return ResponseEntity.ok(response);
    }

    /**
     * 로그아웃
     * POST /api/auth/logout
     *
     * 설명:
     * - access_token 쿠키를 즉시 만료시켜 클라이언트 측 인증 상태를 해제한다.
     * - 서버는 세션을 사용하지 않으므로, 주로 클라이언트 토큰 무효화 역할을 한다.
     *
     * 응답:
     * - 204 No Content
     */
    @AuthApiDocs.Logout
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse httpResponse) {
        authService.logout(httpResponse);
        return ResponseEntity.noContent().build();
    }

    /**
     * 카카오 소셜 로그인
     * POST /api/auth/social-login/kakao
     *
     * 설명:
     * - 프론트엔드에서 받은 인가 코드(or 액세스 토큰)를 사용해
     *   카카오 사용자 정보를 조회하고, 우리 서비스의 User 로 매핑한다.
     * - 신규 카카오 유저라면 소셜 계정을 신규 생성한다.
     * - 로그인 성공 시 로컬 로그인과 동일하게 access_token 쿠키를 세팅한다.
     *
     * 요청:
     * - Body: KakaoLoginRequestDto (ex. authorizationCode 또는 accessToken 등)
     *
     * 응답:
     * - 200 OK
     * - Body: LoginResponseDto (사용자 정보)
     * - Set-Cookie: access_token=...
     */
    @AuthApiDocs.KakaoLogin
    @PostMapping("/social-login/kakao")
    @SecurityRequirement(name = "")
    public ResponseEntity<LoginResponseDto> kakaoLogin(
            @Valid @RequestBody KakaoLoginRequestDto request,
            HttpServletResponse httpResponse
    ) {
        LoginResponseDto response = kakaoAuthService.loginWithKakao(request, httpResponse);
        return ResponseEntity.ok(response);
    }

    /**
     * 로그인 테스트 (쿠키 미사용)
     * POST /api/auth/login-test
     *
     * 설명:
     * - Postman 등으로 토큰과 유저 정보를 Body 로만 확인할 수 있도록 만든 테스트용 API.
     * - 실제 프론트에서는 /login 엔드포인트를 사용해야 한다.
     * - access_token 쿠키는 세팅하지 않고, 응답 Body 에 토큰을 포함해 돌려준다.
     *
     * 요청:
     * - Body: LoginRequestDto
     *
     * 응답:
     * - 200 OK
     * - Body: LoginTestResponseDto { accessToken, user(LoginResponseDto) }
     */
    @AuthApiDocs.LoginTest
    @PostMapping("/login-test")
    @SecurityRequirement(name = "")
    public ResponseEntity<LoginTestResponseDto> loginForTesting(
            @Valid @RequestBody LoginRequestDto request
    ) {
        LoginTestResponseDto response = authService.loginForTest(request);
        return ResponseEntity.ok(response);
    }
}
