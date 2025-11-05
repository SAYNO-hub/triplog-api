package com.triplog.domain.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/trips/{tripId}/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * 일정 타임라인 조회
     * GET /api/v1/trips/{tripId}/schedules
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getScheduleTimeline(
        @PathVariable Long tripId,
        @RequestParam(required = false) Integer dayNumber
    ) {
        log.info("일정 타임라인 조회: tripId={}, dayNumber={}", tripId, dayNumber);

        Map<String, Object> timeline = scheduleService.getScheduleTimeline(tripId, dayNumber);

        return ResponseEntity.ok(timeline);
    }

    /**
     * 일정 통계
     * GET /api/v1/trips/{tripId}/schedules/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getScheduleStats(
        @PathVariable Long tripId
    ) {
        log.info("일정 통계 조회: tripId={}", tripId);

        Map<String, Object> stats = scheduleService.getScheduleStats(tripId);

        return ResponseEntity.ok(stats);
    }
}
