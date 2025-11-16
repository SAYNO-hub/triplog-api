package com.triplog.domain.user.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.docs.PasswordResetApiDocs;
import com.triplog.dto.user.PasswordResetCompleteRequestDto;
import com.triplog.dto.user.PasswordResetLinkRequestDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 비밀번호 재설정(Password Reset) 관련 REST 컨트롤러
 * Base Path: /api/auth/password-reset
 *
 * 담당 기능:
 * - 비로그인 사용자의 비밀번호 재설정 링크 요청
 * - 재설정 토큰 유효성 검증
 * - 새 비밀번호 입력 후 최종 재설정 완료
 */
@RestController
@RequiredArgsConstructor
@PasswordResetApiDocs.PasswordResetTag
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;

    /**
     * 비밀번호 재설정 링크 요청
     * POST /api/auth/password-reset/request
     *
     * 설명:
     * - 사용자가 입력한 이메일로 비밀번호 재설정 링크를 발송한다.
     * - 이메일 존재 여부와 관계없이 항상 202 응답을 반환(보안 목적)
     * - redirect 경로는 프론트엔드 페이지로 이어지는 상대 경로
     *
     * 요청 바디:
     * {
     *   "email": "user@gmail.com",
     *   "redirect": "/password/reset"
     * }
     *
     * 응답:
     * - 202 Accepted
     */
    @PostMapping("/request")
    @PasswordResetApiDocs.RequestPasswordReset
    public ResponseEntity<Void> requestPasswordReset(
            @Valid @RequestBody PasswordResetLinkRequestDto request,
            HttpServletRequest httpRequest
    ) {
        String baseUrl = frontendUrlResolver.resolve(httpRequest);
        magicLinkService.sendPasswordResetLink(request, baseUrl);
        return ResponseEntity.accepted().build();
    }

    /**
     * 비밀번호 재설정 토큰 검증
     * GET /api/auth/password-reset/verify-token?token=xxx
     *
     * 설명:
     * - 이메일 링크에 포함된 토큰의 유효성을 확인한다.
     * - 프론트는 결과(true/false)에 따라 비밀번호 변경 폼 노출 여부 결정
     *
     * 응답:
     * - 200 OK
     *   { "valid": true } 또는 { "valid": false }
     */
    @GetMapping("/verify-token")
    @PasswordResetApiDocs.VerifyToken
    public ResponseEntity<Map<String, Boolean>> verifyPasswordResetToken(
            @RequestParam("token") String token
    ) {
        boolean valid = magicLinkService.verifyToken(token);
        return ResponseEntity.ok(Map.of("valid", valid));
    }

    /**
     * 비밀번호 재설정 완료
     * POST /api/auth/password-reset/complete
     *
     * 설명:
     * - 새 비밀번호 입력과 함께 토큰을 검증하여 실제 비밀번호를 변경한다.
     * - 만료되었거나 이미 사용된 토큰일 경우 예외 발생(MagicLinkService 내부 처리)
     *
     * 요청 바디:
     * {
     *   "token": "xxxx",
     *   "newPassword": "NewP@ssword123"
     * }
     *
     * 응답:
     * - 200 OK
     *   { "message": "비밀번호가 변경되었습니다." }
     */
    @PostMapping("/complete")
    @PasswordResetApiDocs.CompletePasswordReset
    public ResponseEntity<Map<String, String>> completePasswordReset(
            @Valid @RequestBody PasswordResetCompleteRequestDto request
    ) {
        magicLinkService.completePasswordReset(request);
        return ResponseEntity.ok(Map.of("message", "비밀번호가 변경되었습니다."));
    }
}
