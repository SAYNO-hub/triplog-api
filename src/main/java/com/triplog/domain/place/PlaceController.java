package com.triplog.domain.place;

import com.triplog.external.KakaoLocalClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 장소 검색 API
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/places")
@RequiredArgsConstructor
public class PlaceController {

    private final PlaceService placeService;

    /**
     * 장소 검색 (Kakao Local API - 키워드)
     * GET /api/v1/places/search?keyword=강남역 카페&x=127.0276&y=37.4979
     *
     * @param keyword 검색 키워드 (필수)
     * @param x 중심 경도 (선택)
     * @param y 중심 위도 (선택)
     * @param radius 검색 반경(m), 0~20000 (선택, 기본: 5000)
     * @param page 페이지 번호 (선택, 기본: 1)
     * @param size 한 페이지 결과 수 (선택, 기본: 15)
     * @return 검색 결과
     */
    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchPlaces(
        @RequestParam String keyword,
        @RequestParam(required = false) Double x,
        @RequestParam(required = false) Double y,
        @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @RequestParam(required = false, defaultValue = "1") Integer page,
        @RequestParam(required = false, defaultValue = "15") Integer size
    ) {
        log.info("장소 검색: keyword={}, x={}, y={}, radius={}", keyword, x, y, radius);

        List<Map<String, Object>> results = placeService.searchPlacesByKakao(
            keyword, x, y, radius, page, size
        );

        Map<String, Object> response = new HashMap<>();
        response.put("keyword", keyword);
        response.put("total", results.size());
        response.put("results", results);

        return ResponseEntity.ok(response);
    }

    /**
     * 장소 검색 (Kakao Local API - 카테고리)
     * GET /api/v1/places/search/category?category=FD6&x=127.0276&y=37.4979
     *
     * 카테고리 코드:
     * - FD6: 음식점
     * - CE7: 카페
     * - AT4: 관광명소
     * - AD5: 숙박
     * - CT1: 문화시설
     *
     * @param category 카테고리 코드 (필수)
     * @param x 중심 경도 (필수)
     * @param y 중심 위도 (필수)
     * @param radius 검색 반경(m), 0~20000 (선택, 기본: 5000)
     * @param page 페이지 번호 (선택, 기본: 1)
     * @param size 한 페이지 결과 수 (선택, 기본: 15)
     * @return 검색 결과
     */
    @GetMapping("/search/category")
    public ResponseEntity<Map<String, Object>> searchPlacesByCategory(
        @RequestParam String category,
        @RequestParam Double x,
        @RequestParam Double y,
        @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @RequestParam(required = false, defaultValue = "1") Integer page,
        @RequestParam(required = false, defaultValue = "15") Integer size
    ) {
        log.info("카테고리 검색: category={}, x={}, y={}, radius={}", category, x, y, radius);

        List<Map<String, Object>> results = placeService.searchPlacesByCategory(
            category, x, y, radius, page, size
        );

        Map<String, Object> response = new HashMap<>();
        response.put("category", category);
        response.put("total", results.size());
        response.put("results", results);

        return ResponseEntity.ok(response);
    }

    /**
     * 카테고리 코드 목록 조회
     * GET /api/v1/places/categories
     */
    @GetMapping("/categories")
    public ResponseEntity<Map<String, Object>> getCategories() {
        Map<String, String> categories = Map.of(
            "FD6", "음식점",
            "CE7", "카페",
            "AT4", "관광명소",
            "AD5", "숙박",
            "CT1", "문화시설",
            "MT1", "대형마트",
            "CS2", "편의점",
            "PK6", "주차장",
            "SW8", "지하철역",
            "BK9", "은행"
        );

        Map<String, Object> response = new HashMap<>();
        response.put("categories", categories);

        return ResponseEntity.ok(response);
    }

    /**
     * 장소 상세 조회
     * GET /api/v1/places/{placeId}
     */
    @GetMapping("/{placeId}")
    public ResponseEntity<Map<String, Object>> getPlace(
        @PathVariable Long placeId
    ) {
        log.info("장소 상세 조회: placeId={}", placeId);

        Place place = placeService.getPlaceById(placeId);

        Map<String, Object> response = new HashMap<>();
        response.put("id", place.getId());
        response.put("placeName", place.getPlaceName());
        response.put("address", place.getAddress());
        response.put("latitude", place.getLatitude());
        response.put("longitude", place.getLongitude());
        response.put("category", place.getCategory());
        response.put("phone", place.getPhone());
        response.put("rating", place.getRating());
        response.put("photoUrl", place.getPhotoUrl());
        response.put("openingHours", place.getOpeningHours());
        response.put("externalPlaceId", place.getExternalPlaceId());

        return ResponseEntity.ok(response);
    }
}
