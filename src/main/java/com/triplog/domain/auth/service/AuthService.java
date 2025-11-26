package com.triplog.domain.auth.service;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.auth.model.AuthProvider;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.model.User;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.auth.*;
import com.triplog.security.jwe.JweProvider;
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

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JweProvider jweProvider;
    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;

    @Transactional
    public SignupResponseDto signup(SignupRequestDto request, HttpServletRequest httpRequest) {
        User existing = userRepository.findByEmailAndProvider(
                request.getEmail(),
                AuthProvider.LOCAL
        ).orElse(null);

        String encodedPassword = passwordEncoder.encode(request.getPassword());
        User user;

        if (existing != null) {
            if (!existing.isDeleted()) {
                throw new IllegalArgumentException("EMAIL_ALREADY_EXISTS");
            }

            existing.restoreAsLocalUser(
                    encodedPassword,
                    request.getNickname()
            );

            user = existing;
        } else {
            user = User.createLocalUser(
                    request.getEmail(),
                    encodedPassword,
                    request.getNickname()
            );
            userRepository.save(user);
        }

        String baseUrl = frontendUrlResolver.resolve(httpRequest);
        magicLinkService.sendSignupVerifyLink(user.getEmail(), baseUrl);

        return SignupResponseDto.from(user);
    }

    @Transactional(readOnly = true)
    public LoginResponseDto login(LoginRequestDto request, HttpServletResponse httpResponse) {
        User user = authenticateUser(request);
        String token = createAccessToken(user);
        writeAuthCookie(httpResponse, token);

        return LoginResponseDto.from(user);
    }

    @Transactional
    public LoginResponseDto loginWithUser(User user, HttpServletResponse httpResponse) {
        String token = createAccessToken(user);
        writeAuthCookie(httpResponse, token);
        return LoginResponseDto.from(user);
    }

    @Transactional(readOnly = true)
    public LoginTestResponseDto loginForTest(LoginRequestDto request) {
        User user = authenticateUser(request);
        String token = createAccessToken(user);
        LoginResponseDto userInfo = LoginResponseDto.from(user);

        return new LoginTestResponseDto(token, userInfo);
    }

    public void logout(HttpServletResponse httpResponse) {
        clearAuthCookie(httpResponse);
    }

    /** 이메일 + 비밀번호 + 이메일 인증 여부 + 탈퇴 여부까지 공통 검증 */
    private User authenticateUser(LoginRequestDto request) {
        User user = userRepository
                .findByEmailAndProvider(request.getEmail(), AuthProvider.LOCAL)
                .orElseThrow(() -> new IllegalArgumentException("EMAIL_NOT_FOUND"));

        if (user.isDeleted()) {
            throw new IllegalStateException("USER_DELETED");
        }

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
                    user.getId(),
                    user.getEmail(),
                    user.getProvider()
            );
        } catch (Exception e) {
            throw new RuntimeException("TOKEN_GENERATION_FAILED: " + e.getMessage(), e);
        }
    }

    private void writeAuthCookie(HttpServletResponse response, String token) {
        Cookie cookie = new Cookie("access_token", token);
        cookie.setHttpOnly(true);
        cookie.setSecure(true);
        cookie.setPath("/");
        cookie.setMaxAge(60 * 60);
        cookie.setAttribute("SameSite", "None");
        response.addCookie(cookie);
    }

    private void clearAuthCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie("access_token", null);
        cookie.setHttpOnly(true);      // 로그인 때와 동일하게 옵션 맞춰주면 더 안전
        cookie.setSecure(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);           // 즉시 만료
        cookie.setAttribute("SameSite", "None");
        response.addCookie(cookie);
    }
}
