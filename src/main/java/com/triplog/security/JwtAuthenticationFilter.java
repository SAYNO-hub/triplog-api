package com.triplog.security;

import com.nimbusds.jwt.JWTClaimsSet;
import com.triplog.common.JweProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JweProvider jweProvider;

    /**
     * 필터를 완전히 우회할 엔드포인트 지정
     * Spring Security 6 권장 방식: shouldNotFilter() 오버라이드
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return isPublic(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // [주석처리] 기존 방식: doFilterInternal 내부에서 isPublic 체크
        // shouldNotFilter()로 이동하여 필터 자체를 우회하도록 변경
        // if (isPublic(request)) {
        //     filterChain.doFilter(request, response);
        //     return;
        // }

        String token = extractToken(request);

        // 토큰이 없으면 익명으로 진행 (보호 경로는 최종 단계에서 401/403)
        if (token == null || token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            JWTClaimsSet claims = jweProvider.getClaimsFromToken(token);
            String email = claims.getSubject();

            // 최소 권한 (ROLE_USER) 부여
            var authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
            Authentication auth =
                    new UsernamePasswordAuthenticationToken(email, null, authorities);

            SecurityContextHolder.getContext().setAuthentication(auth);

        } catch (Exception e) {
            // 여기서 401 응답을 직접 보내지 않음(공개/에러 응답이 401로 뭉개지는 것 방지)
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    // 공개 엔드포인트 우회 로직
    private boolean isPublic(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String method = request.getMethod();

        if ("OPTIONS".equalsIgnoreCase(method)) return true;      // CORS Preflight

        if (uri.startsWith("/v3/api-docs/")) return true;
        if (uri.equals("/swagger-ui.html")) return true;
        if (uri.startsWith("/swagger-ui/")) return true;
        if (uri.startsWith("/swagger-resources/")) return true;
        if (uri.startsWith("/webjars/")) return true;

        if (uri.startsWith("/api/auth/")) return true;            // 로그인/회원가입/로그아웃
        if (uri.startsWith("/api/test/")) return true;            // 테스트 엔드포인트 (임시)
        if (uri.startsWith("/api/trips/") && uri.contains("/ai/")) return true;  // AI 엔드포인트 (임시)
        if (uri.startsWith("/public/")) return true;              // 공유 링크
        if (uri.equals("/test")) return true;                   // 인증 전 테스트
        if (uri.equals("/error")) return true;                    // 기본 에러 핸들러

        return false;
    }

    private String extractToken(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("access_token".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        String bearer = request.getHeader("Authorization");
        if (bearer != null && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }

        return null;
    }
}
