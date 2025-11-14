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

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JweProvider jweProvider;
    private final MagicLinkService magicLinkService;

    @Transactional
    public SignupResponseDto signup(SignupRequestDto req, HttpServletRequest httpReq) {
        if (userRepository.existsByEmailAndProvider(req.getEmail(), req.getProvider())) {
            throw new IllegalArgumentException("이미 존재하는 이메일입니다.");
        }

        String encoded = passwordEncoder.encode(req.getPassword());
        User user = User.createLocalUser(
                req.getEmail(),
                encoded,
                req.getNickname());
        userRepository.save(user);

        String base = resolveBaseUrl(httpReq);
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
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 이메일입니다."));

        if (user.getPassword() == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        if (!user.isEmailVerified()) {
            throw new IllegalStateException("EMAIL_NOT_VERIFIED"); // todo 텍스트로 변경
        }

        try {
            String token = jweProvider.createToken(
                    user.getEmail(),
                    user.getProvider()   // enum -> String ("LOCAL")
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
            throw new RuntimeException("토큰 생성 실패: " + e.getMessage(), e);
        }
    }

    /**
     * Postman 테스트용 로그인
     * - 쿠키는 세팅하지 않고, 액세스 토큰만 응답 바디로 반환
     */
    @Transactional
    public LoginTestResponseDto loginForTest(LoginRequestDto req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 이메일입니다."));

        if (user.getPassword() == null ||
                !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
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
            throw new RuntimeException("토큰 생성 실패: " + e.getMessage(), e);
        }
    }

    public void logout(HttpServletResponse response) {
        Cookie cookie = new Cookie("access_token", null);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    // todo: 후에 리팩토링으로 한 파일로 합칠 예정
    private String resolveBaseUrl(HttpServletRequest req) {
        String host = req.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank()) ? host : "http://localhost:3000";
    }
}
