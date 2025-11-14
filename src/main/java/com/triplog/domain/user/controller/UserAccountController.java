package com.triplog.domain.user.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.api.UserAccountApi;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserAccountController implements UserAccountApi {

    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;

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
}
