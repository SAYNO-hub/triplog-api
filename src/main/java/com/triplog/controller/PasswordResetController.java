package com.triplog.controller;

import com.triplog.dto.user.PasswordResetConfirmDto;
import com.triplog.dto.user.PasswordResetRequestDto;
import com.triplog.service.MagicLinkService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PasswordResetController {

    private final MagicLinkService magicLinkService;

    /**
     * 비밀번호 재설정 링크 요청 (항상 202)
     */
    @PostMapping("/api/auth/password/request")
    public ResponseEntity<Void> requestReset(@Valid @RequestBody PasswordResetRequestDto req,
                                             HttpServletRequest httpReq) {
        String base = resolveBaseUrl(httpReq); // http://localhost:3000 등 프론트 베이스
        magicLinkService.sendPasswordResetLink(req, base);
        return ResponseEntity.accepted().build();
    }

    /**
     * 토큰 유효성 검증
     */
    @GetMapping("/api/auth/password/verify")
    public ResponseEntity<?> verify(@RequestParam("token") String token) {
        boolean ok = magicLinkService.verifyToken(token);
        return ResponseEntity.ok().body(java.util.Map.of("valid", ok));
    }

    /**
     * 실제 비밀번호 재설정
     */
    @PostMapping("/api/auth/password/reset")
    public ResponseEntity<?> reset(@Valid @RequestBody PasswordResetConfirmDto req) {
        magicLinkService.resetPassword(req);
        return ResponseEntity.ok(java.util.Map.of("message", "비밀번호가 변경되었습니다."));
    }

    private String resolveBaseUrl(HttpServletRequest req) {
        // todo 프론트 도메인으로 바꾸세요. 개발 중엔 요청 헤더/환경변수로 주입 가능
        // 예: X-Frontend-Base-Url 헤더를 프록시에서 넣어주거나, application.yml로 주입
        String host = req.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank())
                ? host
                : "http://localhost:3000"; // Next.js 기본 로컬
    }
}
