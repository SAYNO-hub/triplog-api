package com.triplog.domain.user.controller;

import com.triplog.common.web.FrontendUrlResolver;
import com.triplog.domain.auth.service.AuthService;
import com.triplog.domain.email.service.MagicLinkService;
import com.triplog.domain.user.docs.UserApiDocs;
import com.triplog.domain.user.service.UserService;
import com.triplog.dto.user.MyProfileResponseDto;
import com.triplog.dto.user.NicknameUpdateRequestDto;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * 사용자 계정(User Account) 관련 REST 컨트롤러
 * Base Path: /api/user
 *
 * 담당 기능:
 * - 로그인된 사용자의 비밀번호 변경(확정 전) 링크 요청
 * - 로그인된 사용자의 계정 탈퇴(Soft Delete)
 * - 로그인된 사용자의 기본 정보 조회
 * - 로그인된 사용자의 닉네임 변경
 */
@RestController
@RequiredArgsConstructor
@UserApiDocs.UserAccountTag
@RequestMapping("/api/users")
@SecurityRequirement(name = "bearerAuth")
public class UserController  {

    private final MagicLinkService magicLinkService;
    private final FrontendUrlResolver frontendUrlResolver;
    private final UserService userService;
    private final AuthService authService;

    /**
     * 비밀번호 변경 확인 링크 요청
     * POST /api/user/password-change/request
     *
     * 설명:
     * - 로그인된 사용자의 이메일 주소로 “비밀번호 변경 확인용 매직 링크”를 발송한다.
     * - JWT 인증 필수 (Authentication 에서 email 추출)
     * - 발송 후에는 항상 202 Accepted 반환
     *
     * 응답:
     * - 202 Accepted
     */
    @PostMapping("/password-change/request")
    @UserApiDocs.RequestPasswordChange
    public ResponseEntity<Void> requestPasswordChange(
            Authentication auth,
            HttpServletRequest httpRequest
    ) {
        String email = (String) auth.getPrincipal(); // JwtAuthenticationFilter에서 principal을 email로 세팅했음
        String baseUrl = frontendUrlResolver.resolve(httpRequest);
        magicLinkService.sendPasswordChangeLinkForCurrentUser(email, baseUrl);
        return ResponseEntity.accepted().build();
    }

    /**
     * 회원탈퇴 (Soft Delete)
     * DELETE /api/user
     *
     * 설명:
     * - 인증된 사용자의 계정을 즉시 soft delete 처리한다.
     *   → DB 삭제가 아니라 deletedAt timestamp 를 기록하는 방식.
     * - 탈퇴 후 access_token 쿠키를 삭제해 자동 로그아웃 처리.
     *
     * 응답:
     * - 204 No Content
     */
    @DeleteMapping
    @UserApiDocs.DeleteAccount
    public ResponseEntity<Void> deleteAccount(
            Authentication authentication,
            HttpServletResponse httpResponse
    ) {
        String email = (String) authentication.getPrincipal();

        userService.deleteUserByEmail(email);
        authService.logout(httpResponse); // 쿠키 삭제 (로그아웃 효과)

        return ResponseEntity.noContent().build();
    }

    /**
     * 내 정보 조회
     * GET /api/users/me
     *
     * - 현재 로그인된 사용자의 프로필 정보를 반환
     */
    @GetMapping("/me")
    @UserApiDocs.GetMyProfile
    public ResponseEntity<MyProfileResponseDto> getMyProfile(Authentication authentication) {
        String email = (String) authentication.getPrincipal();
        MyProfileResponseDto profile = userService.getMyProfile(email);
        return ResponseEntity.ok(profile);
    }

    /**
     * 닉네임 변경
     * PATCH /api/users/me/nickname
     *
     * - 현재 로그인된 사용자의 닉네임을 변경
     */
    @PatchMapping("/me/nickname")
    @UserApiDocs.UpdateNickname
    public ResponseEntity<Void> updateNickname(
            Authentication authentication,
            @Valid @RequestBody NicknameUpdateRequestDto request
    ) {
        String email = (String) authentication.getPrincipal();
        userService.updateNickname(email, request.getNickname());
        return ResponseEntity.noContent().build();
    }
}
