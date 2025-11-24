package com.triplog.config;

import com.triplog.common.JweProvider;
import com.triplog.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    @Value("${frontend.server.local}")
    private String localFrontendBaseUrl;

    @Value("${frontend.server.prod}")
    private String prodFrontendBaseUrl;

    @Value("${swagger.server.local}")
    private String localServerUrl;

    @Value("${swagger.server.prod}")
    private String prodServerUrl;

    private final JweProvider jweProvider;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * TODO: [임시] JwtAuthenticationFilter @Bean 등록 제거
     *
     * 문제: 커스텀 필터를 @Bean으로 등록하면 web.ignoring()이 작동하지 않는 이슈 발생
     * 임시 해결: @Bean 등록을 제거하고 filterChain 내부에서 직접 인스턴스 생성 (line 147)
     *
     * 최종 목표:
     * - web.ignoring() 제거
     * - 필터를 @Bean으로 등록하여 Spring 컨테이너가 관리하도록 변경
     * - permitAll() 방식으로 전환하여 필터는 실행되되 인증만 건너뛰도록 수정
     */
    // @Bean
    // public JwtAuthenticationFilter jwtAuthenticationFilter() {
    //     return new JwtAuthenticationFilter(jweProvider);
    // }

    /**
     * TODO: [임시] UserDetailsService 빈 제공
     *
     * 목적: Spring Security가 기본적으로 생성하는 InMemoryUserDetailsManager 자동 생성을 방지
     * 이유: UserDetailsService 빈이 없으면 Spring Boot가 콘솔에 임의 비밀번호를 출력하고
     *       기본 인증 시스템을 활성화하는데, 이 프로젝트는 JWT 기반 인증을 사용하므로 불필요
     *
     * 현재 상태: 실제로는 사용되지 않는 더미(dummy) 빈
     *
     * 최종 목표:
     * - JWT 인증 완전 구현 후에도 이 빈은 유지 필요 (기본 UserDetailsService 생성 방지용)
     * - 또는 application.yml에 spring.security.user 비활성화 설정 추가
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    /**
     * TODO: [임시] WebSecurity 설정 - 특정 경로는 Spring Security 필터 체인을 완전히 우회
     *
     * ⚠️ 보안 리스크: 현재 web.ignoring()으로 인증을 완전히 우회하고 있음
     *
     * 현재 우회 중인 엔드포인트:
     * - /api/auth/**         : 로그인/회원가입 등 인증 관련 (정상)
     * - /api/test/**         : 테스트용 엔드포인트 (임시)
     * - /api/trips/&ast;/ai/** : AI 기능 엔드포인트 (임시 - Swagger/프론트 테스트 편의를 위해)
     *
     * 문제점:
     * 1. AI 엔드포인트가 인증 없이 누구나 호출 가능한 상태
     * 2. 다른 사용자의 여행 ID로 AI 요청 가능 (권한 검증 없음)
     * 3. web.ignoring()은 Spring Security 필터 자체를 건너뛰므로 보안 로그도 남지 않음
     *
     * 최종 목표:
     * - web.ignoring() 메서드 전체 제거
     * - /api/auth/** 만 permitAll()로 설정
     * - /api/test/** 제거 또는 dev 프로필에서만 활성화
     * - AI 엔드포인트는 인증 필수로 변경 + 여행 소유권 검증 추가
     * - filterChain의 authorizeHttpRequests에서 permitAll()로 관리 (필터는 실행되도록)
     *
     * 운영 배포 전 필수 작업:
     * ✅ JWT 인증 완전 구현 및 테스트
     * ✅ AI 엔드포인트에 PreAuthorize 또는 커스텀 인터셉터 추가
     * ✅ 이 메서드 제거 또는 /api/auth/** 만 남기기
     */
    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring()
            .requestMatchers(
                "/api/auth/**",           // 인증 관련 엔드포인트
                "/api/test/**",           // 테스트 엔드포인트 (임시)
                "/api/trips/*/ai/**",     // AI 엔드포인트 (임시 - 인증 우회 중)
                "/api/trips/*/wishlist/**", // 위시리스트 엔드포인트 (임시)
                "/api/places/**",         // 테스트용 임시 우회
                "/api/trips/*/schedules/**", // 테스트용 임시 우회
                "/api/trips/**"           // 테스트용 임시 우회
            );
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // CORS (프론트 포트 맞춰서 추가 가능, 기본 3000 으로 설정)
            .cors(cors -> cors.configurationSource(req -> {
                CorsConfiguration c = new CorsConfiguration();
                c.setAllowedOriginPatterns(List.of(
                        localFrontendBaseUrl,         // 로컬 Next.js
                        prodFrontendBaseUrl,          // 운영 Vercel 프론트
                        localServerUrl,
                        prodServerUrl                 // Swagger UI (triplog-api.shop) 에서 호출할 때
                ));
                c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
                c.setAllowedHeaders(List.of("*"));
                c.setExposedHeaders(List.of("Authorization", "Content-Disposition")); // 프론트에서 토큰/파일명 헤더 읽기 허용
                c.setAllowCredentials(true);
                return c;
            }))

            // CSRF/세션/기본 로그인 비활성화 - JWT 기반 인증만 사용
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)

            .authorizeHttpRequests(auth -> auth
                // CORS preflight (OPTIONS 요청 전부 허용)
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                .requestMatchers(
                        "/v3/api-docs/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**"
                ).permitAll()

                .requestMatchers(
                        "/api/auth/**",
                        "/api/public/**",
                        "/api/test/**",
                        "/actuator/**"
                ).permitAll()

                // AI 및 위시리스트 엔드포인트 (임시 우회)
                .requestMatchers("/api/trips/*/ai/**").permitAll()
                .requestMatchers("/api/trips/*/wishlist/**").permitAll()

                // 테스트용 임시 우회 (TODO: 테스트 후 제거)
                .requestMatchers("/api/places/**").permitAll()
                .requestMatchers("/api/trips/*/schedules/**").permitAll()
                .requestMatchers("/api/trips/**").permitAll()

                // 나머지 API는 인증 필요
                .requestMatchers("/api/**").authenticated()

                // 나머지는 일단 막기 (필요 시 permitAll로 변경)
                .anyRequest().denyAll()
            )

            // 에러 응답(JSON) - 프론트 디버깅 편의
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> {
                    res.setStatus(401);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"error\":\"Unauthorized\"}");
                })
                .accessDeniedHandler((req, res, e) -> {
                    res.setStatus(403);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"error\":\"Forbidden\"}");
                })
            )

            /**
             * TODO: [임시] JwtAuthenticationFilter 직접 인스턴스 생성
             *
             * 문제: 필터를 @Bean으로 등록하면 web.ignoring()이 작동하지 않는 Spring Security 이슈
             * 임시 해결: @Bean 등록 없이 여기서 직접 new JwtAuthenticationFilter() 생성
             *
             * 최종 목표:
             * - web.ignoring() 제거 후 필터를 @Bean으로 등록하여 Spring 컨테이너가 관리하도록 변경
             * - 의존성 주입 및 테스트 용이성 향상
             */
            .addFilterBefore(new JwtAuthenticationFilter(jweProvider), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
