package com.triplog.domain.auth.docs;

import com.triplog.dto.auth.LoginRequestDto;
import com.triplog.dto.auth.LoginResponseDto;
import com.triplog.dto.auth.SignupRequestDto;
import com.triplog.dto.auth.SignupResponseDto;
import com.triplog.dto.auth.kakao.KakaoLoginRequestDto;
import com.triplog.dto.email.EmailVerificationConfirmRequestDto;
import com.triplog.dto.email.EmailVerificationResendRequestDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

public final class AuthApiDocs {

    private AuthApiDocs() {} // 유틸 클래스 방지용

    // =============== 공통 태그 ===============
    @Documented
    @Target(TYPE)
    @Retention(RUNTIME)
    @Tag(
            name = "Auth",
            description = "회원가입 · 로그인 · 이메일 인증 API"
    )
    public @interface AuthTag {}

    // =============== 개별 엔드포인트 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "회원가입 (로컬 계정)",
            description = """
                로컬 계정을 생성하고, 입력한 이메일 주소로 인증 링크를 발송합니다.
                                
                - 아직 이메일 인증이 완료되지 않은 상태입니다.
                - 이메일 내 '인증 링크'를 클릭해야 로그인할 수 있습니다.
                """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = SignupRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Signup Example",
                                    summary = "회원가입 요청 예시",
                                    value = """
                                            {
                                              "email": "user@gmail.com",
                                              "password": "P@ssw0rd!123",
                                              "nickname": "구름이",
                                              "provider": "LOCAL"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "회원가입 성공 (이메일 인증 링크 발송됨)",
                            content = @Content(
                                    schema = @Schema(implementation = SignupResponseDto.class),
                                    examples = @ExampleObject(
                                            name = "Signup Response Example",
                                            value = """
                                                    {
                                                      "id": 1,
                                                      "email": "user@gmail.com",
                                                      "nickname": "구름이",
                                                      "provider": "LOCAL"
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface Signup {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "회원가입 이메일 인증 링크 재발송",
            description = """
                이미 회원가입된 이메일에 대해 인증 링크를 다시 발송합니다.
                                
                - 이미 이메일 인증이 완료된 계정이라면 아무 동작도 하지 않습니다.
                - 존재하지 않는 이메일이어도 보안상 202 응답만 반환합니다.
                """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = EmailVerificationResendRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Resend Email Verify Link Request",
                                    value = """
                                            {
                                              "email": "user@gmail.com"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "202",
                            description = "요청을 정상적으로 접수함 (이메일 존재 여부와 무관하게 동일 응답)"
                    )
            }
    )
    public @interface ResendVerifyLink {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "회원가입 이메일 인증 확정",
            description = """
                이메일에 포함된 토큰을 이용해 회원의 이메일 인증을 완료합니다.
                                
                - 유효한 토큰이면 해당 사용자의 `email_verified` 플래그를 true로 변경합니다.
                - 이미 사용되었거나 만료된 토큰이면 4xx 에러가 발생합니다.
                """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = EmailVerificationConfirmRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Email Verify Request",
                                    value = """
                                            {
                                              "token": "d0b35457f27e481493588d8a5e335a9e"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "이메일 인증 완료",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            value = """
                                                    {
                                                      "message": "이메일 인증이 완료되었습니다."
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface ConfirmSignup {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "로그인 (쿠키 + 바디 응답)",
            description = """
                이메일/비밀번호로 로그인합니다.
                                
                - 성공 시 JWE 액세스 토큰을 `access_token` 쿠키에 저장합니다.
                - 응답 Body에도 액세스 토큰과 기본 사용자 정보가 포함됩니다.
                - 이메일 인증이 완료되지 않은 계정은 로그인할 수 없습니다.
                """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = LoginRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Login Request",
                                    value = """
                                            {
                                              "email": "user@gmail.com",
                                              "password": "P@ssw0rd!123"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "로그인 성공",
                            content = @Content(
                                    schema = @Schema(implementation = LoginResponseDto.class),
                                    examples = @ExampleObject(
                                            name = "Login Response",
                                            value = """
                                                    {
                                                      "id": 1,
                                                      "email": "user@gmail.com",
                                                      "nickname": "구름이",
                                                      "provider": "LOCAL"
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface Login {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "로그아웃",
            description = """
                현재 브라우저에 설정된 `access_token` 쿠키를 제거합니다.
                서버 측 세션은 사용하지 않으므로, 사실상 클라이언트 토큰만 무효화합니다.
                """,
            responses = {
                    @ApiResponse(
                            responseCode = "204",
                            description = "로그아웃 처리 완료 (본문 없음)"
                    )
            }
    )
    public @interface Logout {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "카카오 소셜 로그인",
            description = """
                프론트에서 카카오 로그인 완료 후 전달받은 authorization code를 기반으로
                카카오 액세스 토큰 및 사용자 정보를 조회하고,
                우리 서비스의 User로 회원가입/로그인을 처리합니다.
                                
                - 최종적으로는 로컬 로그인과 동일하게 access_token 쿠키와 사용자 정보를 반환합니다.
                """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = KakaoLoginRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Kakao Login Request",
                                    value = """
                                            {
                                              "authorizationCode": "카카오에서 받은 code 값",
                                              "redirectUri": "http://localhost:3000/auth/kakao/callback"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "카카오 로그인 성공",
                            content = @Content(
                                    schema = @Schema(implementation = LoginResponseDto.class),
                                    examples = @ExampleObject(
                                            name = "Kakao Login Response",
                                            value = """
                                                    {
                                                      "id": 1,
                                                      "email": "user@gmail.com",
                                                      "nickname": "구름이",
                                                      "provider": "KAKAO"
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface KakaoLogin {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "로그인 테스트 (Postman용)",
            description = """
                쿠키 설정 없이 응답 바디로만 토큰을 확인하고 싶을 때 사용하는 테스트용 API입니다.
                                
                - 실제 프론트에서는 `/login` 엔드포인트를 사용해야 합니다.
                """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = LoginRequestDto.class),
                            examples = @ExampleObject(
                                    name = "Login Test Request",
                                    value = """
                                            {
                                              "email": "user@gmail.com",
                                              "password": "P@ssw0rd!123"
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "로그인 성공 (쿠키 미설정, 바디만 반환)",
                            content = @Content(
                                    schema = @Schema(implementation = LoginResponseDto.class),
                                    examples = @ExampleObject(
                                            name = "Login Test Response",
                                            value = """
                                                    {
                                                      "accessToken": "eyJlbmMiOiJBMjU2R0NNIiwiYWxnIjoiZGlyIn0....",
                                                      "user": {
                                                        "id": 1,
                                                        "email": "user@gmail.com",
                                                        "nickname": "구름이",
                                                        "provider": "LOCAL"
                                                      }
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface LoginTest {}
}