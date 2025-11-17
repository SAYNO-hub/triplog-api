package com.triplog.domain.trip;

import com.triplog.domain.trip.dto.TripCreateRequest;
import com.triplog.domain.trip.dto.TripResponseDto;
import com.triplog.domain.trip.dto.TripUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Tag(name = "Trip", description = "여행 관리 API")
@Slf4j
@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;

    /**
     * 여행 생성
     * POST /api/trip
     */
    @Operation(
        summary = "여행 생성",
        description = "새로운 여행을 생성합니다. 여행 제목과 날짜를 입력받아 당일치기 여행을 생성합니다."
    )
    @PostMapping
    public ResponseEntity<Map<String, Object>> createTrip(
        @Parameter(description = "사용자 ID", required = true) @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
        @Parameter(description = "여행 생성 요청 정보", required = true) @RequestBody TripCreateRequest request
    ) {
        log.info("여행 생성: userId={}, request={}", userId, request);

        Trip trip = tripService.createTrip(userId, request);

        Map<String, Object> response = new HashMap<>();
        response.put("tripId", trip.getId());
        response.put("title", trip.getTitle());
        response.put("date", trip.getTravelDate());
        response.put("createdAt", trip.getCreatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 내 여행 목록 조회
     * GET /api/trip
     */
    @Operation(
        summary = "내 여행 목록 조회",
        description = "현재 로그인한 사용자의 모든 여행 목록을 조회합니다."
    )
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
     * GET /api/trip/{tripId}
     */
    @Operation(
        summary = "여행 상세 조회",
        description = "특정 여행의 상세 정보를 조회합니다."
    )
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
     * PATCH /api/trip/{tripId}
     */
    @Operation(
        summary = "여행 수정",
        description = "여행의 제목이나 날짜를 수정합니다. 모든 필드는 선택사항입니다."
    )
    @PatchMapping("/{tripId}")
    public ResponseEntity<Map<String, Object>> updateTrip(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "사용자 ID", required = true) @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
        @Parameter(description = "여행 수정 요청 정보") @RequestBody TripUpdateRequest request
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
     * DELETE /api/trip/{tripId}
     */
    @Operation(
        summary = "여행 삭제",
        description = "여행을 삭제합니다. 여행과 연관된 위시리스트, 일정도 함께 삭제됩니다."
    )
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
