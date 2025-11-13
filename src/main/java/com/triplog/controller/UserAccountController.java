package com.triplog.controller;

import com.triplog.service.MagicLinkService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/me")
@RequiredArgsConstructor
public class UserAccountController {

    private final MagicLinkService magicLinkService;

    /**
     * 로그인 상태에서 "비밀번호 변경 확인 링크"를 내 메일로 보내기
     */
    @PostMapping("/password/request")
    public ResponseEntity<Void> requestPasswordChange(Authentication auth,
                                                      HttpServletRequest httpReq) {
        String email = (String) auth.getPrincipal(); // JwtAuthenticationFilter에서 principal을 email로 세팅했음
        String base = resolveBaseUrl(httpReq);
        magicLinkService.sendPasswordChangeLinkForCurrentUser(email, base);
        return ResponseEntity.accepted().build();
    }

    private String resolveBaseUrl(HttpServletRequest req) {
        String host = req.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank()) ? host : "http://localhost:3000";
    }
}
