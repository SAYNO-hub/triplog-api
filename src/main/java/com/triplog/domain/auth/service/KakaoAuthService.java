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
        KakaoTokenResponseDto tokenResponse =
                kakaoOAuthClient.getAccessToken(
                        request.getAuthorizationCode(),
                        request.getRedirectUri()
                );

        KakaoUserInfoResponseDto userInfo =
                kakaoOAuthClient.getUserInfo(tokenResponse.getAccessToken());

        String email = userInfo.getEmailOrNull();
        String nickname = userInfo.getNicknameOrNull();

        if (email == null) {
            throw new IllegalStateException("KAKAO_EMAIL_NOT_PROVIDED");
        }

        User user = userRepository
                .findByEmailAndProvider(email, AuthProvider.KAKAO)
                .orElse(null);

        if (user == null) {
            // 같은 이메일의 LOCAL 계정이 있어도, 여기서는 KAKAO 전용 계정을 새로 만든다는 전략
            user = User.createSocialUser(email, nickname, AuthProvider.KAKAO);
            user.markEmailVerified();
            user = userRepository.save(user);
        } else {
            // soft delete 체크
            if (user.isDeleted()) {
                throw new IllegalStateException("USER_DELETED");
            }

            // 닉네임 비어 있고 카카오 닉네임 있으면 한 번 채워주기
            if ((user.getNickname() == null || user.getNickname().isBlank())
                    && nickname != null && !nickname.isBlank()) {
                user.updateNickname(nickname);
            }
        }

        return authService.loginWithUser(user, httpResponse);
    }
}