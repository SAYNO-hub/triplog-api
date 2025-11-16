package com.triplog.common.web;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class FrontendUrlResolver {

    @Value("${frontend.server.local}")
    private String localFrontendBaseUrl;

    @Value("${frontend.server.prod}")
    private String prodFrontendBaseUrl;

    private final Environment environment;

    public FrontendUrlResolver(Environment environment) {
        this.environment = environment;
    }

    private static final String FRONTEND_BASE_HEADER = "X-Frontend-Base-Url";

    public String resolve(HttpServletRequest request) {

        // === 0) 디버깅용: 받은 헤더 먼저 확인 ===
        String explicitHeader = request.getHeader(FRONTEND_BASE_HEADER);
        String origin = request.getHeader("Origin");
        String referer = request.getHeader("Referer");

        log.info("[FrontendUrlResolver] explicit={}, origin={}, referer={}",
                explicitHeader, origin, referer);

        // === 1) 우선순위 1: 직접 지정된 헤더 ===
        if (explicitHeader != null && !explicitHeader.isBlank()) {
            log.info("[FrontendUrlResolver] Decided by explicit header = {}", explicitHeader);
            return explicitHeader;
        }

        // === 2) Origin 자동 탐지 ===
        if (origin != null) {
            if (origin.contains("localhost")) {
                log.info("[FrontendUrlResolver] Decided by Origin(local) = {}", localFrontendBaseUrl);
                return localFrontendBaseUrl;
            }
            if (origin.contains("vercel.app") || origin.contains("triplog-front")) {
                log.info("[FrontendUrlResolver] Decided by Origin(prod) = {}", prodFrontendBaseUrl);
                return prodFrontendBaseUrl;
            }
        }

        // === 3) Referer 자동 탐지 ===
        if (referer != null) {
            if (referer.contains("localhost")) {
                log.info("[FrontendUrlResolver] Decided by Referer(local) = {}", localFrontendBaseUrl);
                return localFrontendBaseUrl;
            }
            if (referer.contains("vercel.app") || referer.contains("triplog-front")) {
                log.info("[FrontendUrlResolver] Decided by Referer(prod) = {}", prodFrontendBaseUrl);
                return prodFrontendBaseUrl;
            }
        }

        // === 4) Fallback ===
        // local 프로필일 때는 자동으로 local로 보내기
        boolean isLocalProfile =
                environment.acceptsProfiles("local") ||
                        environment.acceptsProfiles("dev");

        if (isLocalProfile) {
            log.warn("[FrontendUrlResolver] No header detected → Local Profile fallback → {}",
                    localFrontendBaseUrl);
            return localFrontendBaseUrl;
        }

        // 운영일 때는 prod 기본값
        log.warn("[FrontendUrlResolver] No header detected → Prod fallback → {}",
                prodFrontendBaseUrl);
        return prodFrontendBaseUrl;
    }
}