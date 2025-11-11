package com.triplog.domain.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 일정 조회 API (당일치기 여행용)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/trips/{tripId}/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * 일정 전체 조회
     * GET /api/v1/trips/{tripId}/schedule
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getSchedule(
        @PathVariable Long tripId
    ) {
        log.info("일정 조회: tripId={}", tripId);

        Map<String, Object> schedule = scheduleService.getSchedule(tripId);

        return ResponseEntity.ok(schedule);
    }

    /**
     * 경로 정보 조회 (지도 표시용)
     * GET /api/v1/trips/{tripId}/schedule/routes?priority=RECOMMEND
     */
    @GetMapping("/routes")
    public ResponseEntity<Map<String, Object>> getRoutes(
        @PathVariable Long tripId,
        @RequestParam(required = false, defaultValue = "RECOMMEND") String priority
    ) {
        log.info("경로 정보 조회: tripId={}, priority={}", tripId, priority);

        Map<String, Object> routes = scheduleService.getRoutes(tripId, priority);

        return ResponseEntity.ok(routes);
    }

    /**
     * 일정 통계
     * GET /api/v1/trips/{tripId}/schedule/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats(
        @PathVariable Long tripId
    ) {
        log.info("일정 통계 조회: tripId={}", tripId);

        Map<String, Object> stats = scheduleService.getStats(tripId);

        return ResponseEntity.ok(stats);
    }
}
