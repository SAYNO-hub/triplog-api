package com.triplog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Health", description = "서비스 헬스 체크 API")
public class HealthController {

    @Operation(
            summary = "헬스 체크",
            description = """
                    서버가 정상 동작 중인지 확인하기 위한 엔드포인트입니다.
                    
                    - 인프라/모니터링용으로 사용됩니다.
                    - 단순히 \"OK\" 문자열을 반환합니다.
                    """
    )
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }
}
