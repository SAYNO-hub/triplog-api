package com.triplog.domain.schedule;

import com.triplog.dto.ScheduleAddRequest;
import com.triplog.dto.ScheduleBatchRequest;
import com.triplog.dto.ScheduleResponseDto;
import com.triplog.dto.ScheduleUpdateRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/schedules")
@RequiredArgsConstructor
@Tag(
        name = "Schedules",
        description = "일정 조회 · 생성 · 수정 · 삭제 API"
)
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * 일정 조회
     * GET /api/trips/{tripId}/schedules
     */
    @GetMapping
    public ResponseEntity<List<ScheduleResponseDto>> getScheduleItems(
        @PathVariable Long tripId
    ) {
        log.info("일정 조회: tripId={}", tripId);

        List<ScheduleItem> items = scheduleService.getScheduleItems(tripId);

        List<ScheduleResponseDto> response = items.stream()
            .map(ScheduleResponseDto::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 추가 (단일)
     * POST /api/trips/{tripId}/schedules
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> addScheduleItem(
        @PathVariable Long tripId,
        @RequestBody ScheduleAddRequest request
    ) {
        log.info("일정 추가: tripId={}, request={}", tripId, request);

        LocalTime arrivalTime = request.getArrivalTime() != null ?
            LocalTime.parse(request.getArrivalTime()) : null;

        ScheduleItem item = scheduleService.addScheduleItem(
            tripId,
            request.getPlaceId(),
            request.getVisitOrder(),
            arrivalTime,
            request.getDurationMinutes(),
            request.getAiComment()
        );

        Map<String, Object> response = new HashMap<>();
        response.put("scheduleId", item.getId());
        response.put("visitOrder", item.getVisitOrder());
        response.put("message", "일정에 추가되었습니다");

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 일정 일괄 추가
     * POST /api/trips/{tripId}/schedules/batch
     */
    @PostMapping("/batch")
    public ResponseEntity<List<Map<String, Object>>> batchAddScheduleItems(
        @PathVariable Long tripId,
        @RequestBody ScheduleBatchRequest request
    ) {
        log.info("일정 일괄 추가 (v2): tripId={}", tripId);

        List<Map<String, Object>> items = request.getPlaceIds().stream()
            .map(placeIdStr -> {
                Map<String, Object> item = new HashMap<>();
                item.put("placeId", Long.parseLong(placeIdStr));
                return item;
            })
            .toList();

        List<ScheduleItem> scheduleItems = scheduleService.batchAddScheduleItems(tripId, items);

        List<Map<String, Object>> response = scheduleItems.stream()
            .map(item -> {
                Map<String, Object> map = new HashMap<>();
                map.put("scheduleId", item.getId());
                map.put("date", item.getTrip().getTravelDate() != null ?
                    item.getTrip().getTravelDate() : request.getDate());
                map.put("placeId", item.getPlace().getId());
                return map;
            })
            .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 일정 수정
     * PATCH /api/trips/{tripId}/schedules/{scheduleId}
     */
    @PatchMapping("/{scheduleId}")
    public ResponseEntity<Map<String, Object>> updateScheduleItem(
        @PathVariable Long tripId,
        @PathVariable Long scheduleId,
        @RequestBody ScheduleUpdateRequest request
    ) {
        log.info("일정 수정: tripId={}, scheduleId={}", tripId, scheduleId);

        LocalTime arrivalTime = request.getArrivalTime() != null ?
            LocalTime.parse(request.getArrivalTime()) : null;

        ScheduleItem item = scheduleService.updateScheduleItem(
            scheduleId,
            arrivalTime,
            request.getDurationMinutes(),
            request.getUserMemo()
        );

        Map<String, Object> response = new HashMap<>();
        response.put("scheduleId", item.getId());
        response.put("message", "일정이 수정되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 삭제
     * DELETE /api/trips/{tripId}/schedules/{scheduleId}
     */
    @DeleteMapping("/{scheduleId}")
    public ResponseEntity<Void> removeScheduleItem(
        @PathVariable Long tripId,
        @PathVariable Long scheduleId
    ) {
        log.info("일정 삭제: tripId={}, scheduleId={}", tripId, scheduleId);

        scheduleService.removeScheduleItem(scheduleId);

        return ResponseEntity.noContent().build();
    }
}
