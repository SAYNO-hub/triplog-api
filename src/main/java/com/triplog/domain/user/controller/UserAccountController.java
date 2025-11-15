package com.triplog.domain.user.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.auth.service.AuthService;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.api.UserAccountApi;
import com.triplog.domain.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserAccountController implements UserAccountApi {

    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;
    private final UserService userService;
    private final AuthService authService;

    /**
     * 로그인 상태에서 "비밀번호 변경 확인 링크"를 내 메일로 보내기
     */
    @Override
    @PostMapping("/password-change/request")
    public ResponseEntity<Void> requestPasswordChange(
            Authentication auth,
            HttpServletRequest httpRequest
    ) {
        String email = (String) auth.getPrincipal(); // JwtAuthenticationFilter에서 principal을 email로 세팅했음
        String baseUrl = frontendUrlResolver.resolve(httpRequest);
        magicLinkService.sendPasswordChangeLinkForCurrentUser(email, baseUrl);
        return ResponseEntity.accepted().build();
    }

    @Override
    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            Authentication authentication,
            HttpServletResponse httpResponse
    ) {
        String email = (String) authentication.getPrincipal();

        // 1) soft delete
        userService.deleteUserByEmail(email);
        // 2) access_token 쿠키 삭제 (로그아웃 효과)
        authService.logout(httpResponse);

        return ResponseEntity.noContent().build();
    }
}
