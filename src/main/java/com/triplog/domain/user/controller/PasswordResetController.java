package com.triplog.domain.user.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.api.PasswordResetApi;
import com.triplog.dto.user.PasswordResetCompleteRequestDto;
import com.triplog.dto.user.PasswordResetLinkRequestDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/password-reset")
@RequiredArgsConstructor
public class PasswordResetController implements PasswordResetApi {

    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;

    @Override
    @PostMapping("/request")
    public ResponseEntity<Void> requestPasswordReset(
            @Valid @RequestBody PasswordResetLinkRequestDto request,
            HttpServletRequest httpRequest
    ) {
        String baseUrl = frontendUrlResolver.resolve(httpRequest);
        magicLinkService.sendPasswordResetLink(request, baseUrl);
        return ResponseEntity.accepted().build();
    }

    @Override
    @GetMapping("/verify-token")
    public ResponseEntity<Map<String, Boolean>> verifyPasswordResetToken(
            @RequestParam("token") String token
    ) {
        boolean valid = magicLinkService.verifyToken(token);
        return ResponseEntity.ok(Map.of("valid", valid));
    }

    @Override
    @PostMapping("/complete")
    public ResponseEntity<Map<String, String>> completePasswordReset(
            @Valid @RequestBody PasswordResetCompleteRequestDto request
    ) {
        magicLinkService.completePasswordReset(request);
        return ResponseEntity.ok(Map.of("message", "비밀번호가 변경되었습니다."));
    }
}
