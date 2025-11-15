package com.triplog.domain.auth.service;

import com.triplog.domain.auth.model.AuthProvider;
import com.triplog.domain.user.model.User;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.auth.LoginResponseDto;
import com.triplog.dto.auth.kakao.KakaoLoginRequestDto;
import com.triplog.dto.auth.kakao.KakaoTokenResponseDto;
import com.triplog.dto.auth.kakao.KakaoUserInfoResponseDto;
import com.triplog.infra.oauth.kakao.KakaoOAuthClient;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class KakaoAuthService {

    private final KakaoOAuthClient kakaoOAuthClient;
    private final UserRepository userRepository;
    private final AuthService authService;

    @Transactional
    public LoginResponseDto loginWithKakao(
            KakaoLoginRequestDto request,
            HttpServletResponse httpResponse
    ) {
        // 1) code -> access_token
        KakaoTokenResponseDto tokenResponse =
                kakaoOAuthClient.getAccessToken(
                        request.getAuthorizationCode(),
                        request.getRedirectUri()
                );

        // 2) access_token -> kakao user info
        KakaoUserInfoResponseDto userInfo =
                kakaoOAuthClient.getUserInfo(tokenResponse.getAccessToken());

        String email = userInfo.getEmailOrNull();
        String nickname = userInfo.getNicknameOrNull();

        if (email == null) {
            throw new IllegalStateException("KAKAO_EMAIL_NOT_PROVIDED");
        }

        // 3) 우리 시스템 User 조회 or 생성
        User user = userRepository
                .findByEmailAndProvider(email, AuthProvider.KAKAO)
                .orElseGet(() -> {
                    User newUser = User.createSocialUser(email, nickname, AuthProvider.KAKAO);
                    // 소셜 로그인은 일반적으로 이메일 검증을 따로 안 하므로:
                    newUser.markEmailVerified();
                    return userRepository.save(newUser);
                });

        // 4) 기존 AuthService 로직으로 토큰 + 쿠키 + 응답 DTO 발급
        return authService.loginWithUser(user, httpResponse);
    }
}