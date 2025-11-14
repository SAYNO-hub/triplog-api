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
@RequestMapping("/api/trip/{tripId}/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    /**
     * 위시리스트 조회
     * GET /api/trip/{tripId}/wishlist
     */
    @GetMapping
    public ResponseEntity<List<WishlistResponseDto>> getWishlistItems(
        @PathVariable Long tripId
    ) {
        log.info("위시리스트 조회: tripId={}", tripId);

        List<WishlistItem> items = wishlistService.getWishlistItems(tripId, null);

        List<WishlistResponseDto> response = items.stream()
            .map(WishlistResponseDto::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 추가
     * POST /api/trip/{tripId}/wishlist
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
            null, // memo 불필요
            request.getIsAiSuggested()
        );

        Map<String, Object> response = new HashMap<>();
        response.put("wishlistId", item.getId() != null ? item.getId().toString() : null);
        response.put("tripId", tripId.toString());
        response.put("placeId", request.getPlaceId());
        response.put("createdAt", item.getCreatedAt() != null ?
            item.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z" : null);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 위시리스트 삭제
     * DELETE /api/trip/{tripId}/wishlist/{wishlistId}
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
}
