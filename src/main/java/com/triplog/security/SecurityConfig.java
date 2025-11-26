package com.triplog.security;

import com.triplog.domain.user.repository.UserRepository;
import com.triplog.security.jwe.JweAuthenticationFilter;
import com.triplog.security.jwe.JweProvider;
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
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.filter.OncePerRequestFilter;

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
    private final UserRepository userRepository;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** JWT 기반 인증만 사용하므로 기본 UserDetailsService 자동 생성 방지 용도 */
    @Bean
    public UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    public OncePerRequestFilter jweAuthenticationFilter() {
        return new JweAuthenticationFilter(jweProvider, userRepository);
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
                .requestMatchers("/api/**").authenticated()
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

            .addFilterBefore(jweAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
