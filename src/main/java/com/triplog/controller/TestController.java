package com.triplog.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 테스트용 컨트롤러
 */
@RestController
@RequestMapping("/api/test")
@SecurityRequirement(name = "")
@Tag(name = "Test API", description = "테스트 용도 API")
public class TestController {

    @GetMapping("/hello")
    public Map<String, String> hello() {
        return Map.of("message", "Hello! API is working!");
    }
}
