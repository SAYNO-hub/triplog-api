package com.triplog.service;

import com.triplog.common.JweProvider;
import com.triplog.domain.User;
import com.triplog.dto.auth.LoginRequestDto;
import com.triplog.dto.auth.LoginResponseDto;
import com.triplog.dto.auth.SignupRequestDto;
import com.triplog.dto.auth.SignupResponseDto;
import com.triplog.repository.UserRepository;
import jakarta.servlet.http.Cookie;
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

    @Transactional
    public SignupResponseDto signup(SignupRequestDto req) {
        userRepository.findByEmail(req.getEmail())
                .ifPresent(u -> {
                    throw new IllegalArgumentException("이미 존재하는 이메일입니다.");
                });

        User user = new User(req.getEmail(), req.getPassword(), "local");
        user.updateNickname(req.getNickname());
        user.encodePassword(passwordEncoder);
        userRepository.save(user);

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

        try {
            String token = jweProvider.createToken(user.getEmail(), user.getProvider());

            Cookie cookie = new Cookie("access_token", token);
            cookie.setHttpOnly(true);      // JS 접근 불가
            cookie.setSecure(true);        // HTTPS에서만 전송
            cookie.setPath("/");           // 전체 경로에 유효
            cookie.setMaxAge(60 * 60);     // 1시간 유효
            cookie.setAttribute("SameSite", "None");
            response.addCookie(cookie);

            return new LoginResponseDto(
                    token,
                    "Bearer",
                    user.getId(),
                    user.getEmail(),
                    user.getNickname(),
                    user.getProvider()
            );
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
}
