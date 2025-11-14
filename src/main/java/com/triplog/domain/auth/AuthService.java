package com.triplog.domain.auth;

import com.triplog.common.JweProvider;
import com.triplog.domain.email.MagicLinkService;
import com.triplog.domain.user.User;
import com.triplog.domain.user.UserRepository;
import com.triplog.dto.auth.*;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String DEFAULT_FRONTEND_BASE_URL = "http://localhost:3000";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JweProvider jweProvider;
    private final MagicLinkService magicLinkService;

    @Transactional
    public SignupResponseDto signup(SignupRequestDto req, HttpServletRequest httpRequest) {
        if (userRepository.existsByEmailAndProvider(req.getEmail(), req.getProvider())) {
            throw new IllegalArgumentException("EMAIL_ALREADY_EXISTS");
        }

        String encoded = passwordEncoder.encode(req.getPassword());
        User user = User.createLocalUser(
                req.getEmail(),
                encoded,
                req.getNickname());
        userRepository.save(user);

        String base = resolveBaseUrl(httpRequest);
        magicLinkService.sendSignupVerifyLink(user.getEmail(), base);

        return new SignupResponseDto(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getProvider()
        );
    }

    @Transactional
    public LoginResponseDto login(LoginRequestDto req, HttpServletResponse response) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("EMAIL_NOT_FOUND"));

        if (user.getPassword() == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("INVALID_PASSWORD");
        }

        if (!user.isEmailVerified()) {
            throw new IllegalStateException("EMAIL_NOT_VERIFIED");
        }

        try {
            String token = jweProvider.createToken(
                    user.getEmail(),
                    user.getProvider()
            );

            Cookie cookie = new Cookie("access_token", token);
            cookie.setHttpOnly(true);      // JS 접근 불가
            cookie.setSecure(true);        // HTTPS에서만 전송
            cookie.setPath("/");           // 전체 경로에 유효
            cookie.setMaxAge(60 * 60);     // 1시간 유효
            cookie.setAttribute("SameSite", "None");
            response.addCookie(cookie);

            return new LoginResponseDto(
                    user.getId(),
                    user.getEmail(),
                    user.getNickname(),
                    user.getProvider()
            );
        } catch (Exception e) {
            throw new RuntimeException("TOKEN_GENERATION_FAILED: " + e.getMessage(), e);
        }
    }

    /**
     * Postman 테스트용 로그인
     * - 쿠키는 세팅하지 않고, 액세스 토큰만 응답 바디로 반환
     */
    @Transactional
    public LoginTestResponseDto loginForTest(LoginRequestDto req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("EMAIL_NOT_FOUND"));

        if (user.getPassword() == null ||
                !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("INVALID_PASSWORD");
        }

        if (!user.isEmailVerified()) {
            throw new IllegalStateException("EMAIL_NOT_VERIFIED");
        }

        try {
            String token = jweProvider.createToken(
                    user.getEmail(),
                    user.getProvider()
            );

            LoginResponseDto loginResponse = new LoginResponseDto(
                    user.getId(),
                    user.getEmail(),
                    user.getNickname(),
                    user.getProvider()
            );

            return new LoginTestResponseDto(token, loginResponse);
        } catch (Exception e) {
            throw new RuntimeException("TOKEN_GENERATION_FAILED: " + e.getMessage(), e);
        }
    }

    public void logout(HttpServletResponse response) {
        Cookie cookie = new Cookie("access_token", null);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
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
