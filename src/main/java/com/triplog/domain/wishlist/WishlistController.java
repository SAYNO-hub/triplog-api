package com.triplog.domain.wishlist;

import com.triplog.dto.WishlistAddRequest;
import com.triplog.dto.WishlistResponseDto;
import com.triplog.dto.WishlistUpdateMemoRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    /**
     * 위시리스트 조회
     * GET /api/trips/{tripId}/wishlist?status=UNSET
     */
    @GetMapping
    public ResponseEntity<List<WishlistResponseDto>> getWishlistItems(
        @PathVariable Long tripId,
        @RequestParam(required = false) String status
    ) {
        log.info("위시리스트 조회: tripId={}, status={}", tripId, status);

        // status 파라미터를 boolean으로 변환
        Boolean isScheduled = null;
        if ("SCHEDULED".equals(status)) {
            isScheduled = true;
        } else if ("UNSET".equals(status)) {
            isScheduled = false;
        }

        List<WishlistItem> items = wishlistService.getWishlistItems(tripId, isScheduled);

        List<WishlistResponseDto> response = items.stream()
            .map(WishlistResponseDto::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 추가
     * POST /api/trips/{tripId}/wishlist
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> addWishlistItem(
        @PathVariable Long tripId,
        @RequestBody WishlistAddRequest request
    ) {
        log.info("위시리스트 추가: tripId={}, request={}", tripId, request);

        Long placeId = Long.parseLong(request.getPlaceId());
        WishlistItem item = wishlistService.addWishlistItem(
            tripId,
            placeId,
            request.getUserMemo(),
            request.getIsAiSuggested()
        );

        Map<String, Object> response = new HashMap<>();
        response.put("wishlistId", item.getId() != null ? item.getId().toString() : null);
        response.put("tripId", tripId.toString());
        response.put("placeId", request.getPlaceId());
        response.put("status", item.getIsScheduled() ? "SCHEDULED" : "UNSET");
        response.put("createdAt", item.getCreatedAt() != null ?
            item.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z" : null);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 위시리스트 삭제
     * DELETE /api/trips/{tripId}/wishlist/{wishlistId}
     */
    @DeleteMapping("/{wishlistId}")
    public ResponseEntity<Void> removeWishlistItem(
        @PathVariable Long tripId,
        @PathVariable Long wishlistId
    ) {
        log.info("위시리스트 삭제: tripId={}, wishlistId={}", tripId, wishlistId);

        wishlistService.removeWishlistItem(wishlistId);

        return ResponseEntity.noContent().build();
    }

    /**
     * 메모 수정
     * PATCH /api/trips/{tripId}/wishlist/{wishlistId}/memo
     */
    @PatchMapping("/{wishlistId}/memo")
    public ResponseEntity<Map<String, Object>> updateMemo(
        @PathVariable Long tripId,
        @PathVariable Long wishlistId,
        @RequestBody WishlistUpdateMemoRequest request
    ) {
        log.info("메모 수정: tripId={}, wishlistId={}", tripId, wishlistId);

        WishlistItem item = wishlistService.updateMemo(wishlistId, request.getMemo());

        Map<String, Object> response = new HashMap<>();
        response.put("wishlistId", item.getId() != null ? item.getId().toString() : null);
        response.put("userMemo", item.getUserMemo());
        response.put("message", "메모가 수정되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 통계
     * GET /api/trips/{tripId}/wishlist/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getWishlistStats(
        @PathVariable Long tripId
    ) {
        log.info("위시리스트 통계 조회: tripId={}", tripId);

        Map<String, Object> stats = wishlistService.getWishlistStats(tripId);

        return ResponseEntity.ok(stats);
    }
}
