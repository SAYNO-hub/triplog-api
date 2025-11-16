package com.triplog.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FrontendUrlResolver {

    @Value("${frontend.default-base-url}")
    private String defaultFrontendBaseUrl;

    private static final String FRONTEND_BASE_HEADER = "X-Frontend-Base-Url";

    public String resolve(HttpServletRequest request) {
        String host = request.getHeader(FRONTEND_BASE_HEADER);
        return (host != null && !host.isBlank())
                ? host
                : defaultFrontendBaseUrl;
    }
}