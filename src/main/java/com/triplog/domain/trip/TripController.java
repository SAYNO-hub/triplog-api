package com.triplog.domain.trip;

import com.triplog.dto.TripCreateRequest;
import com.triplog.dto.TripResponseDto;
import com.triplog.dto.TripUpdateRequest;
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
    @PostMapping
    public ResponseEntity<Map<String, Object>> createTrip(
        @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
        @RequestBody TripCreateRequest request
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
     * GET /api/trips
     */
    @GetMapping
    public ResponseEntity<List<TripResponseDto>> getMyTrips(
        @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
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
    @GetMapping("/{tripId}")
    public ResponseEntity<TripResponseDto> getTripById(
        @PathVariable Long tripId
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
    @PatchMapping("/{tripId}")
    public ResponseEntity<Map<String, Object>> updateTrip(
        @PathVariable Long tripId,
        @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
        @RequestBody TripUpdateRequest request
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
    @DeleteMapping("/{tripId}")
    public ResponseEntity<Void> deleteTrip(
        @PathVariable Long tripId,
        @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        log.info("여행 삭제: tripId={}, userId={}", tripId, userId);

        tripService.deleteTrip(tripId, userId);

        return ResponseEntity.noContent().build();
    }
}
