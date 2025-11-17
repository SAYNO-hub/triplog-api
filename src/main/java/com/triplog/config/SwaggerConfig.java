package com.triplog.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger (Springdoc OpenAPI) 공통 설정
 */
@Configuration
public class SwaggerConfig {

    @Value("${swagger.server.local}")
    private String localServerUrl;

    @Value("${swagger.server.prod}")
    private String prodServerUrl;

    @Bean
    public OpenAPI triplogOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TripLog API")
                        .version("3.0.0")
                        .description("스마트 여행 도우미 API 문서")
                        .contact(new Contact()
                                .name("TripLog Team")
                                .email("support@triplog.com")
                        )
                )
                .servers(List.of(
                        new Server()
                                .url(prodServerUrl)
                                .description("운영 배포 서버"),
                        new Server()
                                .url(localServerUrl)
                                .description("로컬 개발 서버")
                ))
                // 보안 스키마 (JWT / Bearer)
                .components(new Components()
                        .addSecuritySchemes(
                                "bearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                        )
                )
                .addSecurityItem(
                        new SecurityRequirement().addList("bearerAuth") // 기본 인증 적용
                );
    }

    @Bean
    public GroupedOpenApi allGroup() {
        return GroupedOpenApi.builder()
                .group("all")
                .displayName("[All API]")
                .pathsToMatch("/api/**")
                .build();
    }

    @Bean
    public GroupedOpenApi aiGroup() {
        return GroupedOpenApi.builder()
                .group("ai")
                .displayName("AI API")
                .pathsToMatch(
                        "/api/trips/*/ai/**",
                        "/api/trip-notes/ai/**"
                )
                .build();
    }

    @Bean
    public GroupedOpenApi authGroup() {
        return GroupedOpenApi.builder()
                .group("auth")
                .displayName("Auth & User API")
                .pathsToMatch(
                        "/api/auth/**",   // 로그인/회원가입/이메일/패스워드
                        "/api/user/**"    // 계정 관리(탈퇴, 비번 변경 등)
                )
                .build();
    }

    @Bean
    public GroupedOpenApi placeGroup() {
        return GroupedOpenApi.builder()
                .group("place")
                .displayName("Place API")
                .pathsToMatch("/api/places/**")
                .build();
    }

    @Bean
    public GroupedOpenApi scheduleGroup() {
        return GroupedOpenApi.builder()
                .group("schedule")
                .displayName("Schedule API")
                .pathsToMatch("/api/trips/*/schedules/**")
                .build();
    }

    @Bean
    public GroupedOpenApi shareGroup() {
        return GroupedOpenApi.builder()
                .group("share")
                .displayName("ShareLink API")
                .pathsToMatch(
                        "/api/share-links/**",   // 내 공유 링크 생성/조회
                        "/api/public/share/**"   // 퍼블릭 공유 페이지
                )
                .build();
    }

    @Bean
    public GroupedOpenApi testGroup() {
        return GroupedOpenApi.builder()
                .group("test")
                .displayName("Test API")
                .pathsToMatch("/api/test/**")
                .build();
    }

    @Bean
    public GroupedOpenApi tripGroup() {
        return GroupedOpenApi.builder()
                .group("trip")
                .displayName("Trip API")
                .pathsToMatch("/api/trips/**")
                .build();
    }

    @Bean
    public GroupedOpenApi tripnoteGroup() {
        return GroupedOpenApi.builder()
                .group("tripnote")
                .displayName("Tripnote API")
                .pathsToMatch("/api/trip-notes/**")
                .build();
    }

    @Bean
    public GroupedOpenApi wishlistGroup() {
        return GroupedOpenApi.builder()
                .group("wishlist")
                .displayName("Wishlist API")
                .pathsToMatch("/api/trips/*/wishlist/**")
                .build();
    }
}