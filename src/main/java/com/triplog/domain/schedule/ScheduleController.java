package com.triplog.domain.schedule;

import com.triplog.dto.*;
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
@RequestMapping("/api/trips/{tripId}/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * 일정 조회
     * GET /api/trips/{tripId}/schedule
     */
    @GetMapping
    public ResponseEntity<List<ScheduleResponseDto>> getScheduleItems(
        @PathVariable Long tripId
    ) {
        log.info("일정 조회: tripId={}", tripId);

        List<ScheduleItem> items = scheduleService.getScheduleItems(tripId, null);

        List<ScheduleResponseDto> response = items.stream()
            .map(ScheduleResponseDto::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 추가 (단일)
     * POST /api/trips/{tripId}/schedule
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> addScheduleItem(
        @PathVariable Long tripId,
        @RequestBody ScheduleAddRequest request
    ) {
        log.info("일정 추가: tripId={}, request={}", tripId, request);

        Long placeId = Long.parseLong(request.getPlaceId());
        LocalTime arrivalTime = request.getArrivalTime() != null ?
            LocalTime.parse(request.getArrivalTime()) : null;

        ScheduleItem item = scheduleService.addScheduleItem(
            tripId,
            placeId,
            request.getVisitOrder(),
            arrivalTime,
            request.getDurationMinutes(),
            request.getAiComment()
        );

        Map<String, Object> response = new HashMap<>();
        response.put("scheduleId", item.getId() != null ? item.getId().toString() : null);
        response.put("visitOrder", item.getVisitOrder());
        response.put("message", "일정에 추가되었습니다");

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 일정 일괄 추가 (명세서 경로)
     * POST /api/trips/{tripId}/schedules/batch
     */
    @PostMapping("../schedules/batch")
    public ResponseEntity<List<Map<String, Object>>> batchAddScheduleItemsV2(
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
                map.put("scheduleId", item.getId() != null ? item.getId().toString() : null);
                map.put("date", item.getTrip().getTravelDate() != null ?
                    item.getTrip().getTravelDate().toString() : request.getDate());
                map.put("placeId", item.getPlace().getId() != null ?
                    item.getPlace().getId().toString() : null);
                return map;
            })
            .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 일정 일괄 추가 (레거시)
     * POST /api/trips/{tripId}/schedule/batch
     * @deprecated Use /schedules/batch instead
     */
    @PostMapping("/batch")
    @Deprecated
    public ResponseEntity<Map<String, Object>> batchAddScheduleItems(
        @PathVariable Long tripId,
        @RequestBody Map<String, Object> request
    ) {
        log.info("일정 일괄 추가 (legacy): tripId={}", tripId);

        List<Map<String, Object>> items = (List<Map<String, Object>>) request.get("items");

        List<ScheduleItem> scheduleItems = scheduleService.batchAddScheduleItems(tripId, items);

        Map<String, Object> response = new HashMap<>();
        response.put("count", scheduleItems.size());
        response.put("message", "일정이 일괄 추가되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 수정
     * PATCH /api/trips/{tripId}/schedule/{scheduleId}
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
        response.put("scheduleId", item.getId() != null ? item.getId().toString() : null);
        response.put("message", "일정이 수정되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 순서 변경
     * POST /api/trips/{tripId}/schedule/reorder
     */
    @PostMapping("/reorder")
    public ResponseEntity<Map<String, Object>> reorderScheduleItems(
        @PathVariable Long tripId,
        @RequestBody ScheduleReorderRequest request
    ) {
        log.info("일정 순서 변경: tripId={}", tripId);

        Map<Long, Integer> orderMap = new HashMap<>();
        request.getOrders().forEach((key, value) -> {
            Long scheduleItemId = Long.parseLong(key);
            orderMap.put(scheduleItemId, value);
        });

        scheduleService.reorderScheduleItems(tripId, orderMap);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "일정 순서가 변경되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 삭제
     * DELETE /api/trips/{tripId}/schedule/{scheduleId}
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

    /**
     * 방문 완료 처리
     * POST /api/trips/{tripId}/schedule/{scheduleId}/visit
     */
    @PostMapping("/{scheduleId}/visit")
    public ResponseEntity<Map<String, Object>> markAsVisited(
        @PathVariable Long tripId,
        @PathVariable Long scheduleId,
        @RequestBody(required = false) ScheduleVisitRequest request
    ) {
        log.info("방문 완료 처리: tripId={}, scheduleId={}", tripId, scheduleId);

        Float rating = request != null ? request.getRating() : null;
        String memo = request != null ? request.getMemo() : null;

        ScheduleItem item = scheduleService.markAsVisited(scheduleId, rating, memo);

        Map<String, Object> response = new HashMap<>();
        response.put("scheduleId", item.getId() != null ? item.getId().toString() : null);
        response.put("message", "방문 완료 처리되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 건너뛰기 처리
     * POST /api/trips/{tripId}/schedule/{scheduleId}/skip
     */
    @PostMapping("/{scheduleId}/skip")
    public ResponseEntity<Map<String, Object>> markAsSkipped(
        @PathVariable Long tripId,
        @PathVariable Long scheduleId
    ) {
        log.info("건너뛰기 처리: tripId={}, scheduleId={}", tripId, scheduleId);

        ScheduleItem item = scheduleService.markAsSkipped(scheduleId);

        Map<String, Object> response = new HashMap<>();
        response.put("scheduleId", item.getId() != null ? item.getId().toString() : null);
        response.put("message", "건너뛰기 처리되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 일정 통계
     * GET /api/trips/{tripId}/schedule/stats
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
