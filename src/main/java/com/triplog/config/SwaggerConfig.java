package com.triplog.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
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
                // 기본 API 정보
                .info(new Info()
                        .title("TripLog API")
                        .version("1.0.0")
                        .description("스마트 여행 도우미 API 문서")
                        .contact(new Contact()
                                .name("TripLog Team")
                                .email("support@triplog.com")
                        )
                )
                // 서버 정보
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
                );
    }
}