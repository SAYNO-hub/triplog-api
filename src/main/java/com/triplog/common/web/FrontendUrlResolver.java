package com.triplog.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class FrontendUrlResolver {

    private static final String DEFAULT_FRONTEND_BASE_URL = "http://localhost:3000";
    private static final String FRONTEND_BASE_HEADER = "X-Frontend-Base-Url";

    /**
     * 프론트엔드 베이스 URL 결정
     * 1. 요청 헤더 X-Frontend-Base-Url 이 있으면 그 값 사용
     * 2. 없으면 로컬 개발 기본값(http://localhost:3000) 사용
     */
    public String resolve(HttpServletRequest request) {
        String host = request.getHeader(FRONTEND_BASE_HEADER);
        return (host != null && !host.isBlank())
                ? host
                : DEFAULT_FRONTEND_BASE_URL;
    }
}