package com.triplog.domain.auth;

import com.triplog.domain.email.MagicLinkService;
import com.triplog.dto.user.PasswordResetConfirmDto;
import com.triplog.dto.user.PasswordResetRequestDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Password Reset", description = "비밀번호 재설정(비로그인 사용자) API")
public class PasswordResetController {

    private final MagicLinkService magicLinkService;

    // =====================================================================
    // 1. 비밀번호 재설정 링크 요청 (비로그인)
    // =====================================================================

    @Operation(
            summary = "비밀번호 재설정 링크 요청 (비로그인)",
            description = """
                    입력한 이메일로 비밀번호 재설정 링크를 발송합니다.
                    
                    - 해당 이메일이 존재하지 않아도 보안상 항상 202 Accepted를 반환합니다.
                    - 사용자는 이메일을 통해 `/password/reset` 화면으로 이동합니다.
                    """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = PasswordResetRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Password Reset Request Example",
                                    summary = "비밀번호 재설정 요청 예시",
                                    value = """
                                            {
                                              "email": "user@gmail.com",
                                              "redirect": "/password/reset"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "202",
                            description = "요청 정상 처리 (이메일 존재 여부와 무관)"
                    )
            }
    )
    @PostMapping("/api/auth/password/request")
    public ResponseEntity<Void> requestReset(
            @Valid @RequestBody PasswordResetRequestDto req,
            HttpServletRequest httpReq
    ) {
        String base = resolveBaseUrl(httpReq);
        magicLinkService.sendPasswordResetLink(req, base);
        return ResponseEntity.accepted().build();
    }

    // =====================================================================
    // 2. 비밀번호 재설정 토큰 검증
    // =====================================================================

    @Operation(
            summary = "비밀번호 재설정 토큰 검증",
            description = """
                    이메일로 전달된 비밀번호 재설정 링크에 포함된 `token`이 유효한지 확인합니다.
                    
                    - 유효하면 { "valid": true }
                    - 만료되었거나 이미 사용된 토큰은 { "valid": false }
                    - 프론트는 이 API를 호출하여 비밀번호 변경 폼을 보여줄지 결정합니다.
                    """,
            parameters = {
                    @io.swagger.v3.oas.annotations.Parameter(
                            name = "token",
                            description = "비밀번호 재설정 토큰",
                            required = true,
                            example = "a93f84bd9f3b41e8b27a1b6c830f5a92"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "토큰 검증 결과",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Verify Token Response",
                                            value = """
                                                    {
                                                      "valid": true
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    @GetMapping("/api/auth/password/verify")
    public ResponseEntity<?> verify(@RequestParam("token") String token) {
        boolean ok = magicLinkService.verifyToken(token);
        return ResponseEntity.ok().body(java.util.Map.of("valid", ok));
    }

    // =====================================================================
    // 3. 비밀번호 재설정 완료
    // =====================================================================

    @Operation(
            summary = "비밀번호 재설정 완료",
            description = """
                    유효한 토큰과 새 비밀번호를 입력하여 실제 비밀번호를 변경합니다.
                    
                    - 성공 시: { "message": "비밀번호가 변경되었습니다." }
                    - 만료되었거나 사용된 토큰이면 4xx 에러가 발생합니다.
                    """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = PasswordResetConfirmDto.class),
                            examples = @ExampleObject(
                                    name = "Password Reset Confirm Example",
                                    value = """
                                            {
                                              "token": "a93f84bd9f3b41e8b27a1b6c830f5a92",
                                              "newPassword": "NewP@ssword123!"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "비밀번호 변경 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Password Reset Success Response",
                                            value = """
                                                    {
                                                      "message": "비밀번호가 변경되었습니다."
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    @PostMapping("/api/auth/password/reset")
    public ResponseEntity<?> reset(
            @Valid @RequestBody PasswordResetConfirmDto req
    ) {
        magicLinkService.resetPassword(req);
        return ResponseEntity.ok(java.util.Map.of("message", "비밀번호가 변경되었습니다."));
    }

    /**
     * 개발 단계용: 프론트엔드 베이스 URL 결정
     * - 실제 배포 환경에서는 게이트웨이/프록시나 설정 파일에서 주입받도록 교체 예정
     */
    private String resolveBaseUrl(HttpServletRequest req) {
        String host = req.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank())
                ? host
                : "http://localhost:3000"; // Next.js 기본 로컬
    }
}
