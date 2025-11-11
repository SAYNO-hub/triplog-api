package com.triplog.domain.placeitem;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 장소 관리 API (당일치기 여행용)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/trips/{tripId}/places")
@RequiredArgsConstructor
public class PlaceItemController {

    private final PlaceItemService placeItemService;

    /**
     * 장소 목록 조회
     * GET /api/v1/trips/{tripId}/places
     */
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getPlaceItems(
        @PathVariable Long tripId,
        @RequestParam(required = false, defaultValue = "false") Boolean scheduledOnly
    ) {
        log.info("장소 목록 조회: tripId={}, scheduledOnly={}", tripId, scheduledOnly);

        List<Map<String, Object>> places;
        if (scheduledOnly) {
            // 일정이 확정된 것만 (visitOrder가 있는 것)
            places = placeItemService.getScheduledPlaceItems(tripId);
        } else {
            // 전체 조회
            places = placeItemService.getPlaceItems(tripId);
        }

        return ResponseEntity.ok(places);
    }

    /**
     * 장소 상세 조회
     * GET /api/v1/trips/{tripId}/places/{placeItemId}
     */
    @GetMapping("/{placeItemId}")
    public ResponseEntity<Map<String, Object>> getPlaceItem(
        @PathVariable Long tripId,
        @PathVariable Long placeItemId
    ) {
        log.info("장소 상세 조회: tripId={}, placeItemId={}", tripId, placeItemId);

        Map<String, Object> place = placeItemService.getPlaceItem(tripId, placeItemId);

        return ResponseEntity.ok(place);
    }

    /**
     * 장소 추가
     * POST /api/v1/trips/{tripId}/places
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> addPlaceItem(
        @PathVariable Long tripId,
        @RequestBody AddPlaceRequest request
    ) {
        log.info("장소 추가: tripId={}, request={}", tripId, request);

        Map<String, Object> place;

        if (request.placeId() != null) {
            // 기존 Place로 추가
            place = placeItemService.addPlaceItem(tripId, request.placeId(), request.userMemo());
        } else if (request.externalPlaceId() != null) {
            // 외부 Place ID로 추가 (Kakao Place ID 등)
            place = placeItemService.addPlaceItemByExternalId(
                tripId, request.externalPlaceId(), request.userMemo());
        } else {
            throw new IllegalArgumentException("placeId 또는 externalPlaceId가 필요합니다");
        }

        return ResponseEntity.ok(place);
    }

    /**
     * 메모 수정
     * PUT /api/v1/trips/{tripId}/places/{placeItemId}/memo
     */
    @PutMapping("/{placeItemId}/memo")
    public ResponseEntity<Map<String, Object>> updateMemo(
        @PathVariable Long tripId,
        @PathVariable Long placeItemId,
        @RequestBody UpdateMemoRequest request
    ) {
        log.info("메모 수정: tripId={}, placeItemId={}", tripId, placeItemId);

        Map<String, Object> place = placeItemService.updateMemo(
            tripId, placeItemId, request.userMemo());

        return ResponseEntity.ok(place);
    }

    /**
     * 방문 순서 변경 (드래그 앤 드롭)
     * PUT /api/v1/trips/{tripId}/places/reorder
     */
    @PutMapping("/reorder")
    public ResponseEntity<List<Map<String, Object>>> updateVisitOrders(
        @PathVariable Long tripId,
        @RequestBody ReorderRequest request
    ) {
        log.info("방문 순서 변경: tripId={}, placeItemIds={}", tripId, request.placeItemIds());

        List<Map<String, Object>> places = placeItemService.updateVisitOrders(
            tripId, request.placeItemIds());

        return ResponseEntity.ok(places);
    }

    /**
     * 방문 완료 처리
     * POST /api/v1/trips/{tripId}/places/{placeItemId}/visited
     */
    @PostMapping("/{placeItemId}/visited")
    public ResponseEntity<Map<String, Object>> markAsVisited(
        @PathVariable Long tripId,
        @PathVariable Long placeItemId,
        @RequestBody(required = false) MarkVisitedRequest request
    ) {
        log.info("방문 완료 처리: tripId={}, placeItemId={}", tripId, placeItemId);

        LocalDateTime visitedAt = request != null && request.visitedAt() != null ?
            request.visitedAt() : LocalDateTime.now();
        Float userRating = request != null ? request.userRating() : null;
        String userMemo = request != null ? request.userMemo() : null;

        Map<String, Object> place = placeItemService.markAsVisited(
            tripId, placeItemId, visitedAt, userRating, userMemo);

        return ResponseEntity.ok(place);
    }

    /**
     * 건너뛰기 처리
     * POST /api/v1/trips/{tripId}/places/{placeItemId}/skip
     */
    @PostMapping("/{placeItemId}/skip")
    public ResponseEntity<Map<String, Object>> markAsSkipped(
        @PathVariable Long tripId,
        @PathVariable Long placeItemId
    ) {
        log.info("건너뛰기 처리: tripId={}, placeItemId={}", tripId, placeItemId);

        Map<String, Object> place = placeItemService.markAsSkipped(tripId, placeItemId);

        return ResponseEntity.ok(place);
    }

    /**
     * 장소 삭제
     * DELETE /api/v1/trips/{tripId}/places/{placeItemId}
     */
    @DeleteMapping("/{placeItemId}")
    public ResponseEntity<Void> deletePlaceItem(
        @PathVariable Long tripId,
        @PathVariable Long placeItemId
    ) {
        log.info("장소 삭제: tripId={}, placeItemId={}", tripId, placeItemId);

        placeItemService.deletePlaceItem(tripId, placeItemId);

        return ResponseEntity.noContent().build();
    }

    /**
     * 통계 조회
     * GET /api/v1/trips/{tripId}/places/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats(
        @PathVariable Long tripId
    ) {
        log.info("장소 통계 조회: tripId={}", tripId);

        Map<String, Object> stats = placeItemService.getStats(tripId);

        return ResponseEntity.ok(stats);
    }

    // ========== Request DTOs ==========

    public record AddPlaceRequest(
        Long placeId,           // 기존 Place ID
        String externalPlaceId, // 외부 Place ID (Kakao 등)
        String userMemo
    ) {}

    public record UpdateMemoRequest(
        String userMemo
    ) {}

    public record ReorderRequest(
        List<Long> placeItemIds  // 순서대로 나열된 PlaceItem ID 목록
    ) {}

    public record MarkVisitedRequest(
        LocalDateTime visitedAt,
        Float userRating,
        String userMemo
    ) {}
}
