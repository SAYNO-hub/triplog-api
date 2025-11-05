package com.triplog.domain.wishlist;

import com.triplog.domain.place.PlaceService;
import com.triplog.dto.PlaceSearchRequest;
import com.triplog.dto.PlaceSearchResponse;
import com.triplog.dto.WishlistDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/trips/{tripId}")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;
    private final PlaceService placeService;

    /**
     * 장소 검색
     * GET /api/v1/trips/{tripId}/places/search
     */
    @GetMapping("/places/search")
    public ResponseEntity<PlaceSearchResponse> searchPlaces(
        @PathVariable Long tripId,
        @RequestParam String query,
        @RequestParam(required = false) java.math.BigDecimal latitude,
        @RequestParam(required = false) java.math.BigDecimal longitude,
        @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @RequestParam(required = false) String type,
        @RequestParam(required = false, defaultValue = "20") Integer maxResults
    ) {
        log.info("장소 검색: tripId={}, query={}", tripId, query);

        PlaceSearchRequest request = PlaceSearchRequest.builder()
            .query(query)
            .latitude(latitude)
            .longitude(longitude)
            .radius(radius)
            .type(type)
            .maxResults(maxResults)
            .build();

        PlaceSearchResponse response = placeService.searchPlaces(request);

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 목록 조회
     * GET /api/v1/trips/{tripId}/wishlists
     */
    @GetMapping("/wishlists")
    public ResponseEntity<Map<String, Object>> getWishlists(
        @PathVariable Long tripId,
        @RequestParam(required = false, defaultValue = "nearby") String filter,
        @RequestParam(required = false, defaultValue = "100") Integer radius
    ) {
        log.info("위시리스트 조회: tripId={}, filter={}", tripId, filter);

        List<WishlistDto> wishlists = wishlistService.getWishlists(tripId, filter, radius);
        WishlistService.WishlistStats stats = wishlistService.getWishlistStats(tripId);

        return ResponseEntity.ok(Map.of(
            "wishlists", wishlists,
            "stats", Map.of(
                "total", stats.total(),
                "wishlist", stats.wishlist(),
                "visited", stats.visited()
            )
        ));
    }

    /**
     * 위시리스트 그룹핑 조회
     * GET /api/v1/trips/{tripId}/wishlists/grouped
     */
    @GetMapping("/wishlists/grouped")
    public ResponseEntity<Map<String, List<WishlistDto>>> getWishlistsGrouped(
        @PathVariable Long tripId,
        @RequestParam(defaultValue = "country") String groupBy
    ) {
        log.info("위시리스트 그룹핑 조회: tripId={}, groupBy={}", tripId, groupBy);

        Map<String, List<WishlistDto>> grouped = wishlistService.getWishlistsGrouped(tripId, groupBy);

        return ResponseEntity.ok(grouped);
    }

    /**
     * 위시리스트 추가
     * POST /api/v1/trips/{tripId}/wishlists
     */
    @PostMapping("/wishlists")
    public ResponseEntity<WishlistDto> addWishlist(
        @PathVariable Long tripId,
        @RequestBody WishlistDto.CreateRequest request
    ) {
        log.info("위시리스트 추가: tripId={}", tripId);

        WishlistDto wishlist = wishlistService.addWishlist(tripId, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(wishlist);
    }

    /**
     * 위시리스트 수정
     * PATCH /api/v1/trips/{tripId}/wishlists/{wishlistId}
     */
    @PatchMapping("/wishlists/{wishlistId}")
    public ResponseEntity<WishlistDto> updateWishlist(
        @PathVariable Long tripId,
        @PathVariable Long wishlistId,
        @RequestBody WishlistDto.UpdateRequest request
    ) {
        log.info("위시리스트 수정: tripId={}, wishlistId={}", tripId, wishlistId);

        WishlistDto wishlist = wishlistService.updateWishlist(tripId, wishlistId, request);

        return ResponseEntity.ok(wishlist);
    }

    /**
     * 방문 완료 처리
     * POST /api/v1/trips/{tripId}/wishlists/{wishlistId}/visit
     */
    @PostMapping("/wishlists/{wishlistId}/visit")
    public ResponseEntity<WishlistDto> markAsVisited(
        @PathVariable Long tripId,
        @PathVariable Long wishlistId,
        @RequestBody WishlistDto.MarkVisitedRequest request
    ) {
        log.info("방문 완료 처리: tripId={}, wishlistId={}", tripId, wishlistId);

        WishlistDto wishlist = wishlistService.markAsVisited(tripId, wishlistId, request);

        return ResponseEntity.ok(wishlist);
    }

    /**
     * 위시리스트 삭제
     * DELETE /api/v1/trips/{tripId}/wishlists/{wishlistId}
     */
    @DeleteMapping("/wishlists/{wishlistId}")
    public ResponseEntity<Void> deleteWishlist(
        @PathVariable Long tripId,
        @PathVariable Long wishlistId
    ) {
        log.info("위시리스트 삭제: tripId={}, wishlistId={}", tripId, wishlistId);

        wishlistService.deleteWishlist(tripId, wishlistId);

        return ResponseEntity.noContent().build();
    }

    /**
     * AI 추천 위시리스트 저장
     * PATCH /api/v1/trips/{tripId}/wishlists/{wishlistId}/save
     */
    @PatchMapping("/wishlists/{wishlistId}/save")
    public ResponseEntity<WishlistDto> saveAiSuggestion(
        @PathVariable Long tripId,
        @PathVariable Long wishlistId
    ) {
        log.info("AI 추천 저장: tripId={}, wishlistId={}", tripId, wishlistId);

        WishlistDto wishlist = wishlistService.saveAiSuggestion(tripId, wishlistId);

        return ResponseEntity.ok(wishlist);
    }
}
