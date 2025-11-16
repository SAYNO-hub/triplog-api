package com.triplog.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger (Springdoc OpenAPI) 설정
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("TripLog API")
                .version("1.0.0")
                .description("스마트 여행 도우미 API 문서")
                .contact(new Contact()
                    .name("TripLog Team")
                    .email("support@triplog.com")))
            .servers(List.of(
                new Server()
                    .url("https://triplog-api.shop")
                    .description("운영 배포 서버"),
                new Server()
                    .url("http://localhost:8080")
                    .description("개발 서버")
            ));
    }
}
