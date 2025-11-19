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

    // [주석처리] @Bean 등록 제거 - web.ignoring() 작동을 위해
    // 커스텀 필터가 @Bean으로 등록되면 web.ignoring()이 작동하지 않는 이슈 해결
    // @Bean
    // public JwtAuthenticationFilter jwtAuthenticationFilter() {
    //     return new JwtAuthenticationFilter(jweProvider);
    // }

    /**
     * UserDetailsService 빈 제공 (임시)
     * Spring Security의 InMemoryUserDetailsManager 자동 생성을 방지하기 위한 빈
     * JWT 기반 인증을 사용하므로 실제로는 사용하지 않음
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    /**
     * WebSecurity 설정 - 특정 경로는 Spring Security 필터 체인을 완전히 우회 (임시)
     * 테스트 목적으로 인증 없이 접근 가능하도록 설정
     */
    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring()
            .requestMatchers(
                "/api/auth/**",           // 인증 관련 엔드포인트
                "/api/test/**",           // 테스트 엔드포인트
                "/api/trips/*/ai/**"      // AI 엔드포인트 (임시)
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

                // AI 엔드포인트 (임시) - Spring Security 6에서 wildcard 패턴 정상 지원
                .requestMatchers("/api/trips/*/ai/**").permitAll()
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

            // JWE 필터를 UsernamePasswordAuthenticationFilter 앞에 배치
            // @Bean 등록 제거하고 직접 생성하여 web.ignoring() 작동 보장
            .addFilterBefore(new JwtAuthenticationFilter(jweProvider), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
