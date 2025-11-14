package com.triplog.domain.user.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

@Tag(name = "User Account", description = "로그인 사용자 계정 관련 API (비밀번호 변경 등)")
public interface UserAccountApi {

    // =====================================================================
    // 1. 비밀번호 변경 확인 링크 요청 (로그인 사용자)
    // =====================================================================

    @Operation(
            summary = "비밀번호 변경 확인 링크 요청 (로그인 사용자)",
            description = """
                로그인된 사용자의 이메일 주소로 '비밀번호 변경 확인'용 매직 링크를 발송합니다.
                
                - 요청 바디는 필요하지 않습니다.
                - 항상 202 Accepted 를 반환합니다.
                """,
            responses = @ApiResponse(
                    responseCode = "202",
                    description = "요청 정상 처리 (메일 발송 여부와 관계 없이 동일 응답)"
            )
    )

    ResponseEntity<Void> requestPasswordChange(
            Authentication authentication,
            HttpServletRequest httpRequest
    );

    // =====================================================================
    // 2. 회원탈퇴 (로그인 사용자)
    // =====================================================================

    @Operation(
            summary = "회원탈퇴 (로그인 사용자)",
            description = """
                로그인된 사용자의 계정을 탈퇴 처리합니다.
                - 실제로 DB에서 삭제하지 않고, deletedAt 을 채우는 soft delete 방식입니다.
                - 성공 시 204 No Content 를 반환합니다.
                """,
            responses = @ApiResponse(
                    responseCode = "204",
                    description = "회원탈퇴 완료 (본문 없음)"
            )
    )

    ResponseEntity<Void> deleteAccount(
            Authentication authentication,
            HttpServletResponse httpResponse
    );
}