package com.triplog.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FrontendUrlResolver {

    @Value("${frontend.server.local}")
    private String localFrontendBaseUrl;

    @Value("${frontend.server.prod}")
    private String prodFrontendBaseUrl;

    private static final String FRONTEND_BASE_HEADER = "X-Frontend-Base-Url";

    public String resolve(HttpServletRequest request) {
        // 1) 우선순위 1: 헤더가 명시적으로 주어졌으면 그것 사용
        String explicit = request.getHeader(FRONTEND_BASE_HEADER);
        if (explicit != null && !explicit.isBlank()) {
            return explicit;
        }

        // 2) Origin 기반 자동 판별
        String origin = request.getHeader("Origin");
        if (origin != null) {
            if (origin.contains("localhost")) {
                return localFrontendBaseUrl;  // 로컬 개발 환경
            }
            if (origin.contains("vercel.app") || origin.contains("triplog-front")) {
                return prodFrontendBaseUrl;   // 운영 환경
            }
        }

        // 3) Referer 기반 자동 판별 (Origin이 없을 수도 있으므로)
        String referer = request.getHeader("Referer");
        if (referer != null) {
            if (referer.contains("localhost")) {
                return localFrontendBaseUrl;
            }
            if (referer.contains("vercel.app") || referer.contains("triplog-front")) {
                return prodFrontendBaseUrl;
            }
        }

        // 4) 자동 판단 실패 → fallback: 운영 URL로 (또는 로컬로 바꿀 수 있음)
        return prodFrontendBaseUrl;
    }
}
