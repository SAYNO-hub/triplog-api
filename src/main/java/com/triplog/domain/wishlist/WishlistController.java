package com.triplog.domain.wishlist;

import com.triplog.dto.WishlistAddRequest;
import com.triplog.dto.WishlistResponseDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/wishlist")
@RequiredArgsConstructor
@Tag(
        name = "Wishlist",
        description = "위시리스트 조회 · 추가 · 삭제 API"
)
public class WishlistController {

    private final WishlistService wishlistService;

    /**
     * 위시리스트 조회
     * GET /api/trips/{tripId}/wishlist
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
     * POST /api/trips/{tripId}/wishlist
     */
    @PostMapping
    public ResponseEntity<WishlistResponseDto> addWishlistItem(
        @PathVariable Long tripId,
        @RequestBody WishlistAddRequest request
    ) {
        log.info("위시리스트 추가: tripId={}, request={}", tripId, request);

        WishlistItem item = wishlistService.addWishlistItem(
            tripId,
            request.getKakaoPlaceId(),
            request.getName(),
            request.getCategory(),
            request.getAddress(),
            request.getLat(),
            request.getLng(),
            request.getImageUrl(),
            request.getPhone()
        );

        WishlistResponseDto response = WishlistResponseDto.from(item);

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
}
