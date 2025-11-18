package com.triplog.domain.schedule;

import com.triplog.dto.ScheduleAddRequest;
import com.triplog.dto.ScheduleBatchRequest;
import com.triplog.dto.ScheduleResponseDto;
import com.triplog.dto.ScheduleUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
    @Operation(
        summary = "해당 여행의 일정 목록 조회",
        description = """
            특정 여행의 모든 일정을 조회합니다.

            **일정 리스트 표시 (오늘의 트립노트 방문후 리스트)**
            - 여행의 확정된 일정 목록을 가져옵니다
            - date 쿼리로 특정 날짜의 일정만 필터링 가능
            - status 쿼리로 방문 전/후 구분 가능
            - 방문 순서(visitOrder)대로 정렬되어 반환됩니다

            **쿼리 파라미터:**
            - date (선택): 특정 날짜 (예: "2025-11-02")
            - status (선택): "BEFORE_VISIT" (방문 전) 또는 "AFTER_VISIT" (방문 후)
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "일정 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        [
                          {
                            "scheduleId": 222,
                            "visitOrder": 1,
                            "arrivalTime": "09:00",
                            "durationMinutes": 120,
                            "place": {
                              "placeId": 100,
                              "placeName": "제주오설록 티뮤지엄",
                              "address": "제주 서귀포시 안덕면 신화역사로 15"
                            },
                            "status": "AFTER_VISIT"
                          },
                          {
                            "scheduleId": 223,
                            "visitOrder": 2,
                            "arrivalTime": "11:30",
                            "durationMinutes": 60,
                            "place": {
                              "placeId": 101,
                              "placeName": "성산일출봉",
                              "address": "제주 서귀포시 성산읍 성산리"
                            },
                            "status": "BEFORE_VISIT"
                          }
                        ]
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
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
     * POST /api/trips/{tripId}/schedules
     */
    @Operation(
        summary = "일정 추가 (단일 장소)",
        description = """
            여행 일정에 단일 장소를 추가합니다.

            - 위시리스트의 장소를 일정으로 확정할 때 사용합니다
            - 방문 순서, 도착 시간, 예상 소요 시간을 지정할 수 있습니다
            - AI가 추천한 코멘트를 함께 저장할 수 있습니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "일정이 성공적으로 추가됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "scheduleId": 222,
                          "visitOrder": 1,
                          "message": "일정에 추가되었습니다"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "404", description = "여행 또는 장소를 찾을 수 없음")
    })
    @PostMapping
    public ResponseEntity<Map<String, Object>> addScheduleItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 추가 정보", required = true) @RequestBody ScheduleAddRequest request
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
    @Operation(
        summary = "일정 일괄 추가 (AI 추천 확정)",
        description = """
            여행 일정에 여러 장소를 한 번에 추가합니다.

            **AI 플래너에서 일정 확정 시 사용**
            - AI가 추천한 여러 장소를 한 번에 일정으로 확정합니다
            - 날짜와 장소 ID 목록을 전달하면 자동으로 일정이 생성됩니다
            - 방문 순서는 placeIds 배열 순서대로 자동 설정됩니다
            - 생성된 모든 일정 정보가 배열로 반환됩니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "일정들이 성공적으로 추가됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        [
                          {
                            "scheduleId": 222,
                            "date": "2025-11-02",
                            "status": "BEFORE_VISIT",
                            "placeId": 100
                          },
                          {
                            "scheduleId": 223,
                            "date": "2025-11-02",
                            "status": "BEFORE_VISIT",
                            "placeId": 101
                          }
                        ]
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (placeIds 누락)"),
        @ApiResponse(responseCode = "404", description = "여행 또는 장소를 찾을 수 없음")
    })
    @PostMapping("/batch")
    public ResponseEntity<List<Map<String, Object>>> batchAddScheduleItems(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일괄 추가할 장소 ID 목록", required = true) @RequestBody ScheduleBatchRequest request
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
    @Operation(
        summary = "일정 수정",
        description = """
            일정의 도착 시간, 소요 시간, 사용자 메모 등을 수정합니다.

            - 확정된 일정의 세부 정보를 조정할 수 있습니다
            - arrivalTime: 도착 예정 시간 (HH:mm 형식)
            - durationMinutes: 예상 소요 시간 (분 단위)
            - userMemo: 사용자가 작성한 개인 메모
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "일정이 성공적으로 수정됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "scheduleId": 222,
                          "message": "일정이 수정되었습니다"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "404", description = "일정을 찾을 수 없음")
    })
    @PatchMapping("/{scheduleId}")
    public ResponseEntity<Map<String, Object>> updateScheduleItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 ID", required = true) @PathVariable Long scheduleId,
        @Parameter(description = "일정 수정 정보", required = true) @RequestBody ScheduleUpdateRequest request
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
    @Operation(
        summary = "일정에서 장소 삭제",
        description = """
            여행 일정에서 특정 장소를 삭제합니다.

            - 확정된 일정을 취소하고 삭제합니다
            - 삭제 후에도 해당 장소가 위시리스트에 있다면 위시리스트는 유지됩니다
            - 일정이 삭제되면 다른 일정의 방문 순서가 자동으로 재조정됩니다
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "일정이 성공적으로 삭제됨 (응답 본문 없음)"),
        @ApiResponse(responseCode = "404", description = "일정을 찾을 수 없음")
    })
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
