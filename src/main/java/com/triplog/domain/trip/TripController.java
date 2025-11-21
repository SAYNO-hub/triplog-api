package com.triplog.domain.trip;

import com.triplog.dto.TripCreateRequest;
import com.triplog.dto.TripResponseDto;
import com.triplog.dto.TripUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
@Tag(
        name = "Trips",
        description = "여행 생성 · 조회 · 삭제 API"
)
public class TripController {

    private final TripService tripService;

    /**
     * 여행 생성
     * POST /api/trips
     */
    @Operation(
        summary = "새 여행 생성",
        description = """
            새로운 여행을 생성합니다.

            **메인페이지 "새로운 여행 만들기" 기능**
            - 여행 제목과 날짜를 입력받아 새 여행을 생성합니다
            - 생성된 여행에 대한 ID와 기본 정보가 반환됩니다
            - 생성 후 위시리스트와 일정을 추가할 수 있습니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "여행이 성공적으로 생성됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "tripId": 456,
                          "title": "제주도 힐링 여행",
                          "travelDate": "2025-11-01",
                          "createdAt": "2025-10-01T10:00:00"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (필수 필드 누락)")
    })
    @PostMapping
    public ResponseEntity<Map<String, Object>> createTrip(
        @Parameter(description = "사용자 ID", required = true) @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
        @Parameter(description = "여행 생성 정보", required = true) @Valid @RequestBody TripCreateRequest request
    ) {
        log.info("여행 생성: userId={}, request={}", userId, request);

        Trip trip = tripService.createTrip(userId, request);

        Map<String, Object> response = new HashMap<>();
        response.put("tripId", trip.getId());
        response.put("title", trip.getTitle());
        response.put("travelDate", trip.getTravelDate());
        response.put("createdAt", trip.getCreatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 내 여행 목록 조회
     * GET /api/trips
     */
    @Operation(
        summary = "내 모든 여행 목록 조회",
        description = """
            현재 로그인한 사용자의 모든 여행 목록을 조회합니다.

            **메인페이지 "내 여행 일정" 목록 표시**
            - 사용자가 생성한 모든 여행이 최신순으로 정렬되어 반환됩니다
            - 각 여행의 ID, 제목, 날짜 정보가 포함됩니다
            - 여행을 클릭하면 해당 여행의 상세 페이지로 이동할 수 있습니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "여행 목록 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        [
                          {
                            "tripId": 456,
                            "title": "제주도 힐링 여행",
                            "travelDate": "2025-11-01"
                          },
                          {
                            "tripId": 789,
                            "title": "부산 맛집 탐방",
                            "travelDate": "2025-12-15"
                          }
                        ]
                        """
                )
            )
        )
    })
    @GetMapping
    public ResponseEntity<List<TripResponseDto>> getMyTrips(
        @Parameter(description = "사용자 ID", required = true) @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        log.info("내 여행 목록 조회: userId={}", userId);

        List<Trip> trips = tripService.getMyTrips(userId);

        List<TripResponseDto> response = trips.stream()
            .map(TripResponseDto::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * 여행 상세 조회
     * GET /api/trips/{tripId}
     */
    @Operation(
        summary = "특정 여행 상세 정보 조회",
        description = """
            특정 여행의 상세 정보를 조회합니다.

            - 여행 ID를 통해 해당 여행의 모든 정보를 가져옵니다
            - 제목, 날짜, 생성 시간 등 여행의 기본 정보가 반환됩니다
            - 여행 상세 페이지 진입 시 사용됩니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "여행 상세 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "tripId": 456,
                          "userId": 123,
                          "title": "제주도 힐링 여행",
                          "travelDate": "2025-11-01",
                          "createdAt": "2025-10-01T10:00:00"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @GetMapping("/{tripId}")
    public ResponseEntity<TripResponseDto> getTripById(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId
    ) {
        log.info("여행 상세 조회: tripId={}", tripId);

        Trip trip = tripService.getTripById(tripId);
        TripResponseDto response = TripResponseDto.from(trip);

        return ResponseEntity.ok(response);
    }

    /**
     * 여행 수정
     * PATCH /api/trips/{tripId}
     */
    @Operation(
        summary = "여행 정보 수정",
        description = """
            여행의 제목, 날짜 등 정보를 수정합니다.

            - 여행 제목이나 날짜를 변경할 수 있습니다
            - 본인이 생성한 여행만 수정 가능합니다
            - 수정된 내용은 즉시 반영됩니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "여행이 성공적으로 수정됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "tripId": 456,
                          "message": "여행이 수정되었습니다"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @PatchMapping("/{tripId}")
    public ResponseEntity<Map<String, Object>> updateTrip(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "사용자 ID", required = true) @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
        @Parameter(description = "여행 수정 정보", required = true) @RequestBody TripUpdateRequest request
    ) {
        log.info("여행 수정: tripId={}, userId={}, request={}", tripId, userId, request);

        Trip trip = tripService.updateTrip(tripId, userId, request);

        Map<String, Object> response = new HashMap<>();
        response.put("tripId", trip.getId());
        response.put("message", "여행이 수정되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 여행 삭제
     * DELETE /api/trips/{tripId}
     */
    @Operation(
        summary = "여행 삭제",
        description = """
            여행을 삭제합니다.

            - 여행과 함께 연관된 위시리스트, 일정 등이 모두 삭제됩니다
            - 본인이 생성한 여행만 삭제 가능합니다
            - 삭제된 데이터는 복구할 수 없으니 주의하세요
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "여행이 성공적으로 삭제됨 (응답 본문 없음)"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @DeleteMapping("/{tripId}")
    public ResponseEntity<Void> deleteTrip(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "사용자 ID", required = true) @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        log.info("여행 삭제: tripId={}, userId={}", tripId, userId);

        tripService.deleteTrip(tripId, userId);

        return ResponseEntity.noContent().build();
    }
}
