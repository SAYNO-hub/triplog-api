package com.triplog.domain.user.docs;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

@Tag(name = "User Account", description = "로그인 사용자 계정 관련 API (비밀번호 변경 등)")
public final class UserApiDocs {

    private UserApiDocs() {} // 유틸 클래스 방지: 인스턴스 생성 금지

    // =============== 공통 태그 ===============
    @Documented
    @Target(TYPE)
    @Retention(RUNTIME)
    @Tag(
            name = "User Account",
            description = "로그인 사용자 계정 관련 API (비밀번호 변경 등)"
    )
    public @interface UserAccountTag {}

    // =============== 개별 엔드포인트 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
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
    public @interface RequestPasswordChange {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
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
    public @interface DeleteAccount {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "내 정보 조회",
            description = "현재 로그인된 사용자의 프로필 정보를 조회합니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "401", description = "인증 실패")
    })
    public @interface GetMyProfile {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "닉네임 변경",
            description = "현재 로그인된 사용자의 닉네임을 변경합니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "변경 성공"),
            @ApiResponse(responseCode = "400", description = "유효하지 않은 닉네임"),
            @ApiResponse(responseCode = "401", description = "인증 실패")
    })
    public @interface UpdateNickname {}
}