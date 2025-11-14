package com.triplog.domain.user.controller;

import com.triplog.domain.email.service.MagicLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "User Account", description = "로그인 사용자 계정 관련 API (닉네임 변경 / 비밀번호 변경 / 회원 탈퇴 등)")
public class UserAccountController {

    private static final String DEFAULT_FRONTEND_BASE_URL = "http://localhost:3000";

    private final MagicLinkService magicLinkService;

    /**
     * 로그인 상태에서 "비밀번호 변경 확인 링크"를 내 메일로 보내기
     */
    @Operation(
        summary = "비밀번호 변경 확인 링크 요청 (로그인 사용자)",
        description = """
                로그인된 사용자의 이메일 주소로 "비밀번호 변경 확인"용 매직 링크를 발송합니다.
                
                - 요청에는 별도 바디가 필요하지 않습니다.
                - 인증된 사용자의 이메일은 JWT(JWE)에서 추출되어 `Authentication.getPrincipal()`에 들어있다고 가정합니다.
                - 보안상, 항상 202 Accepted 로 응답하며 내부적으로만 발송 여부를 관리합니다.
                """,
        responses = {
            @ApiResponse(
                    responseCode = "202",
                    description = "요청 정상 처리 (메일 발송 여부와 관계 없이 동일 응답)"
            )
        }
    )
    @PostMapping("/password-change/request")
    public ResponseEntity<Void> requestPasswordChange(
            Authentication auth,
            HttpServletRequest httpRequest
    ) {
        String email = (String) auth.getPrincipal(); // JwtAuthenticationFilter에서 principal을 email로 세팅했음
        String baseUrl = resolveBaseUrl(httpRequest);
        magicLinkService.sendPasswordChangeLinkForCurrentUser(email, baseUrl);
        return ResponseEntity.accepted().build();
    }

    /**
     * 개발 단계용: 프론트엔드 베이스 URL 결정
     * - 실제 배포 환경에서는 게이트웨이/프록시나 설정 파일에서 주입받도록 교체 예정
     */
    private String resolveBaseUrl(HttpServletRequest request) {
        String host = request.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank())
                ? host
                : DEFAULT_FRONTEND_BASE_URL;
    }
}
