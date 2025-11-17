package com.triplog.domain.wishlist;

import com.triplog.domain.wishlist.dto.WishlistAddRequest;
import com.triplog.domain.wishlist.dto.WishlistResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Wishlist", description = "위시리스트 관리 API")
@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    /**
     * 위시리스트 조회
     * GET /api/trip/{tripId}/wishlist
     */
    @Operation(
        summary = "위시리스트 조회",
        description = "여행의 위시리스트에 담긴 모든 장소를 조회합니다."
    )
    @GetMapping
    public ResponseEntity<List<WishlistResponseDto>> getWishlistItems(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId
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
    @Operation(
        summary = "위시리스트 추가",
        description = "여행의 위시리스트에 새로운 장소를 추가합니다. 장소 정보와 함께 좌표, 이미지 등을 저장할 수 있습니다."
    )
    @PostMapping
    public ResponseEntity<WishlistResponseDto> addWishlistItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "위시리스트 추가 요청 정보", required = true) @RequestBody WishlistAddRequest request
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
     * DELETE /api/trip/{tripId}/wishlist/{wishlistId}
     */
    @Operation(
        summary = "위시리스트 삭제",
        description = "위시리스트에서 특정 장소를 삭제합니다."
    )
    @DeleteMapping("/{wishlistId}")
    public ResponseEntity<Void> removeWishlistItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "위시리스트 항목 ID", required = true) @PathVariable Long wishlistId
    ) {
        log.info("위시리스트 삭제: tripId={}, wishlistId={}", tripId, wishlistId);

        wishlistService.removeWishlistItem(wishlistId);

        return ResponseEntity.noContent().build();
    }
}
