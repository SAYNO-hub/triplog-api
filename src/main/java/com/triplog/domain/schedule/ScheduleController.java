package com.triplog.domain.schedule;

import com.triplog.domain.schedule.dto.ScheduleAddRequest;
import com.triplog.domain.schedule.dto.ScheduleBatchRequest;
import com.triplog.domain.schedule.dto.ScheduleResponseDto;
import com.triplog.domain.schedule.dto.ScheduleUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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

@Tag(name = "Schedule", description = "일정 관리 API")
@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    /**
     * 일정 조회
     * GET /api/trip/{tripId}/schedules
     */
    @Operation(
        summary = "일정 조회",
        description = "여행의 모든 일정을 조회합니다. 방문 순서대로 정렬되어 반환됩니다."
    )
    @GetMapping
    public ResponseEntity<List<ScheduleResponseDto>> getScheduleItems(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId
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
     * POST /api/trip/{tripId}/schedules
     */
    @Operation(
        summary = "일정 추가 (단일)",
        description = "여행 일정에 장소를 하나 추가합니다. 도착 시간, 체류 시간, AI 코멘트를 함께 저장할 수 있습니다."
    )
    @PostMapping
    public ResponseEntity<Map<String, Object>> addScheduleItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 추가 요청 정보", required = true) @RequestBody ScheduleAddRequest request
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
     * POST /api/trip/{tripId}/schedules/batch
     */
    @Operation(
        summary = "일정 일괄 추가",
        description = "여행 일정에 여러 장소를 한번에 추가합니다. 주로 AI가 추천한 일정을 적용할 때 사용됩니다."
    )
    @PostMapping("/batch")
    public ResponseEntity<List<Map<String, Object>>> batchAddScheduleItems(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 일괄 추가 요청 정보", required = true) @RequestBody ScheduleBatchRequest request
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
     * PATCH /api/trip/{tripId}/schedules/{scheduleId}
     */
    @Operation(
        summary = "일정 수정",
        description = "일정의 도착 시간, 체류 시간, 사용자 메모를 수정합니다. 모든 필드는 선택사항입니다."
    )
    @PatchMapping("/{scheduleId}")
    public ResponseEntity<Map<String, Object>> updateScheduleItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 ID", required = true) @PathVariable Long scheduleId,
        @Parameter(description = "일정 수정 요청 정보") @RequestBody ScheduleUpdateRequest request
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
     * DELETE /api/trip/{tripId}/schedules/{scheduleId}
     */
    @Operation(
        summary = "일정 삭제",
        description = "일정에서 특정 장소를 삭제합니다."
    )
    @DeleteMapping("/{scheduleId}")
    public ResponseEntity<Void> removeScheduleItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 ID", required = true) @PathVariable Long scheduleId
    ) {
        log.info("일정 삭제: tripId={}, scheduleId={}", tripId, scheduleId);

        scheduleService.removeScheduleItem(scheduleId);

        return ResponseEntity.noContent().build();
    }
}
