package com.triplog.domain.auth;

import com.triplog.common.JweProvider;
import com.triplog.domain.email.MagicLinkService;
import com.triplog.domain.user.User;
import com.triplog.domain.user.UserRepository;
import com.triplog.dto.auth.*;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String DEFAULT_FRONTEND_BASE_URL = "http://localhost:3000";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JweProvider jweProvider;
    private final MagicLinkService magicLinkService;

    // =====================================================
    // 회원가입
    // =====================================================

    @Transactional
    public SignupResponseDto signup(SignupRequestDto request, HttpServletRequest httpRequest) {
        if (userRepository.existsByEmailAndProvider(request.getEmail(), AuthProvider.LOCAL)) {
            throw new IllegalArgumentException("EMAIL_ALREADY_EXISTS");
        }

        String encodedPassword = passwordEncoder.encode(request.getPassword());

        User user = User.createLocalUser(
                request.getEmail(),
                encodedPassword,
                request.getNickname()
        );
        userRepository.save(user);

        String frontendBaseUrl = resolveBaseUrl(httpRequest);
        magicLinkService.sendSignupVerifyLink(user.getEmail(), frontendBaseUrl);

        return new SignupResponseDto(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getProvider()
        );
    }

    // =====================================================
    // 로그인 (쿠키 + 바디)
    // =====================================================

    @Transactional(readOnly = true)
    public LoginResponseDto login(LoginRequestDto request, HttpServletResponse httpResponse) {
        User user = authenticateUser(request);
        String token = createAccessToken(user);

        // 쿠키 세팅
        Cookie cookie = new Cookie("access_token", token);
        cookie.setHttpOnly(true);      // JS 접근 불가
        cookie.setSecure(true);        // HTTPS에서만 전송
        cookie.setPath("/");           // 전체 경로
        cookie.setMaxAge(60 * 60);     // 1시간
        cookie.setAttribute("SameSite", "None");
        httpResponse.addCookie(cookie);

        return buildLoginResponse(user);
    }

    // =====================================================
    // 로그인 테스트 (쿠키 X, 바디로만 토큰 확인)
    // =====================================================

    @Transactional(readOnly = true)
    public LoginTestResponseDto loginForTest(LoginRequestDto request) {
        User user = authenticateUser(request);
        String token = createAccessToken(user);
        LoginResponseDto userInfo = buildLoginResponse(user);

        return new LoginTestResponseDto(token, userInfo);
    }

    // =====================================================
    // 로그아웃
    // =====================================================

    public void logout(HttpServletResponse httpResponse) {
        Cookie cookie = new Cookie("access_token", null);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        httpResponse.addCookie(cookie);
    }

    // =====================================================
    // 내부 공통 메서드
    // =====================================================

    /** 이메일 + 비밀번호 + 이메일 인증 여부까지 공통 검증 */
    private User authenticateUser(LoginRequestDto request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("EMAIL_NOT_FOUND"));

        if (user.getPassword() == null ||
                !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("INVALID_PASSWORD");
        }

        if (!user.isEmailVerified()) {
            throw new IllegalStateException("EMAIL_NOT_VERIFIED");
        }

        return user;
    }

    /** JWE 액세스 토큰 생성 공통 메서드 */
    private String createAccessToken(User user) {
        try {
            return jweProvider.createToken(
                    user.getEmail(),
                    user.getProvider()
            );
        } catch (Exception e) {
            throw new RuntimeException("TOKEN_GENERATION_FAILED: " + e.getMessage(), e);
        }
    }

    /** 클라이언트에 내려줄 로그인 응답 DTO 구성 */
    private LoginResponseDto buildLoginResponse(User user) {
        return new LoginResponseDto(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getProvider()
        );
    }

    // todo: 후에 리팩토링으로 한 파일로 합칠 예정
    /**
     * 개발 단계용: 프론트엔드 베이스 URL 결정
     * - 실제 배포 환경에서는 게이트웨이/프록시나 설정 파일에서 주입받도록 교체 예정
     */
    private String resolveBaseUrl(HttpServletRequest request) {
        String host = request.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank())
                ? host
                : DEFAULT_FRONTEND_BASE_URL;
    }
}
