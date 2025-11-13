package com.triplog.controller;

import com.triplog.dto.auth.*;
import com.triplog.repository.UserRepository;
import com.triplog.service.AuthService;
import com.triplog.service.MagicLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "회원가입 · 로그인 · 이메일 인증 API")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final MagicLinkService magicLinkService;

    // =====================================================================
    // 1. 회원가입
    // =====================================================================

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
                                              "password": "P@ssw0rd!",
                                              "nickname": "구름이",
                                              "provider": "local"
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
                                                      "provider": "local"
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    @PostMapping("/signup")
    public ResponseEntity<SignupResponseDto> signup(
            @Valid @RequestBody SignupRequestDto request,
            HttpServletRequest httpReq
    ) {
        SignupResponseDto body = authService.signup(request, httpReq);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    // =====================================================================
    // 2. 이메일 인증 링크 재발송
    // =====================================================================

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
                            schema = @Schema(implementation = EmailOnlyDto.class),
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
    @PostMapping("/email/resend")
    public ResponseEntity<Void> resendVerifyLink(
            @RequestBody EmailOnlyDto req,
            HttpServletRequest httpReq
    ) {
        userRepository.findByEmail(req.getEmail()).ifPresent(u -> {
            if (!u.isEmailVerified()) {
                String base = resolveBaseUrl(httpReq);
                magicLinkService.sendSignupVerifyLink(u.getEmail(), base);
            }
        });
        return ResponseEntity.accepted().build();
    }

    // =====================================================================
    // 3. 이메일 인증 완료 처리 (토큰 검증)
    // =====================================================================

    @Operation(
            summary = "회원가입 이메일 인증 확정",
            description = """
                    이메일에 포함된 토큰을 이용해 회원의 이메일 인증을 완료합니다.
                    
                    - 유효한 토큰이면 해당 사용자의 `emailVerified` 플래그를 true로 변경합니다.
                    - 이미 사용되었거나 만료된 토큰이면 4xx 에러가 발생합니다.
                    """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = TokenOnlyDto.class),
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
    @PostMapping("/email/verify")
    public ResponseEntity<Map<String, Object>> confirmSignupByToken(@RequestBody TokenOnlyDto req) {
        magicLinkService.verifySignupTokenAndMarkUser(req.getToken());
        return ResponseEntity.ok(Map.of("message", "이메일 인증이 완료되었습니다."));
    }

    // =====================================================================
    // 4. 로그인
    // =====================================================================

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
                                              "password": "P@ssw0rd!"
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
                                                      "accessToken": "eyJlbmMiOiJBMjU2R0NNIiwiYWxnIjoiZGlyIn0....",
                                                      "tokenType": "Bearer",
                                                      "id": 1,
                                                      "email": "user@gmail.com",
                                                      "nickname": "구름이",
                                                      "provider": "local"
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletResponse response
    ) {
        LoginResponseDto body = authService.login(request, response);
        return ResponseEntity.ok(body);
    }

    // =====================================================================
    // 5. 로그아웃
    // =====================================================================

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
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        authService.logout(response);
        return ResponseEntity.noContent().build();
    }

    // =====================================================================
    // 6. 로그인 테스트 (쿠키 없이 토큰만 확인용)
    // =====================================================================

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
                                              "password": "P@ssw0rd!"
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
                                                      "tokenType": "Bearer",
                                                      "id": 1,
                                                      "email": "user@gmail.com",
                                                      "nickname": "구름이",
                                                      "provider": "local"
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    @PostMapping("/login-test")
    public ResponseEntity<LoginResponseDto> loginForTesting(
            @Valid @RequestBody LoginRequestDto request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.login(request, response));
    }


    /**
     * 개발 단계용: 프론트엔드 베이스 URL 결정
     * - 실제 배포 환경에서는 게이트웨이/프록시나 설정 파일에서 주입받도록 교체 예정
     */
    private String resolveBaseUrl(HttpServletRequest req) {
        String host = req.getHeader("X-Frontend-Base-Url");
        return (host != null && !host.isBlank()) ? host : "http://localhost:3000";
    }
}
