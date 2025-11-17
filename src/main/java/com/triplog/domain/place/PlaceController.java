package com.triplog.domain.place;

import com.triplog.domain.place.dto.PlaceDetailResponseDto;
import com.triplog.external.KakaoLocalClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Place", description = "장소 검색 API (Kakao Local)")
@Slf4j
@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceController {

    private final PlaceService placeService;

    /**
     * 장소 검색 (Kakao Local API - 키워드)
     * GET /api/places/search?keyword=강남역 카페&longitude=127.0276&latitude=37.4979
     *
     * @param keyword 검색 키워드 (필수)
     * @param longitude 중심 경도 (선택)
     * @param latitude 중심 위도 (선택)
     * @param radius 검색 반경(m), 0~20000 (선택, 기본: 5000)
     * @param page 페이지 번호 (선택, 기본: 1)
     * @param size 한 페이지 결과 수 (선택, 기본: 15)
     * @return 검색 결과
     */
    @Operation(
        summary = "장소 키워드 검색",
        description = "Kakao Local API를 사용하여 키워드로 장소를 검색합니다. 경도/위도를 지정하면 해당 위치 중심으로 검색됩니다."
    )
    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchPlaces(
        @Parameter(description = "검색 키워드", required = true, example = "강남역 카페") @RequestParam String keyword,
        @Parameter(description = "중심 경도", example = "127.0276") @RequestParam(required = false) Double longitude,
        @Parameter(description = "중심 위도", example = "37.4979") @RequestParam(required = false) Double latitude,
        @Parameter(description = "검색 반경(m), 0~20000", example = "5000") @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @Parameter(description = "페이지 번호", example = "1") @RequestParam(required = false, defaultValue = "1") Integer page,
        @Parameter(description = "한 페이지 결과 수", example = "15") @RequestParam(required = false, defaultValue = "15") Integer size
    ) {
        log.info("장소 검색: keyword={}, longitude={}, latitude={}, radius={}", keyword, longitude, latitude, radius);

        List<Map<String, Object>> results = placeService.searchPlacesByKakao(
            keyword, longitude, latitude, radius, page, size
        );

        Map<String, Object> response = new HashMap<>();
        response.put("keyword", keyword);
        response.put("total", results.size());
        response.put("results", results);

        return ResponseEntity.ok(response);
    }

    /**
     * 장소 검색 (Kakao Local API - 카테고리)
     * GET /api/places/search/category?category=FD6&longitude=127.0276&latitude=37.4979
     *
     * 카테고리 코드:
     * - FD6: 음식점
     * - CE7: 카페
     * - AT4: 관광명소
     * - AD5: 숙박
     * - CT1: 문화시설
     *
     * @param category 카테고리 코드 (필수)
     * @param longitude 중심 경도 (필수)
     * @param latitude 중심 위도 (필수)
     * @param radius 검색 반경(m), 0~20000 (선택, 기본: 5000)
     * @param page 페이지 번호 (선택, 기본: 1)
     * @param size 한 페이지 결과 수 (선택, 기본: 15)
     * @return 검색 결과
     */
    @Operation(
        summary = "장소 카테고리 검색",
        description = "Kakao Local API를 사용하여 카테고리로 장소를 검색합니다. 특정 위치 주변의 음식점, 카페, 관광명소 등을 찾을 수 있습니다."
    )
    @GetMapping("/search/category")
    public ResponseEntity<Map<String, Object>> searchPlacesByCategory(
        @Parameter(description = "카테고리 코드 (FD6: 음식점, CE7: 카페, AT4: 관광명소 등)", required = true, example = "FD6") @RequestParam String category,
        @Parameter(description = "중심 경도", required = true, example = "127.0276") @RequestParam Double longitude,
        @Parameter(description = "중심 위도", required = true, example = "37.4979") @RequestParam Double latitude,
        @Parameter(description = "검색 반경(m), 0~20000", example = "5000") @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @Parameter(description = "페이지 번호", example = "1") @RequestParam(required = false, defaultValue = "1") Integer page,
        @Parameter(description = "한 페이지 결과 수", example = "15") @RequestParam(required = false, defaultValue = "15") Integer size
    ) {
        log.info("카테고리 검색: category={}, longitude={}, latitude={}, radius={}", category, longitude, latitude, radius);

        List<Map<String, Object>> results = placeService.searchPlacesByCategory(
            category, longitude, latitude, radius, page, size
        );

        Map<String, Object> response = new HashMap<>();
        response.put("category", category);
        response.put("total", results.size());
        response.put("results", results);

        return ResponseEntity.ok(response);
    }

    /**
     * 카테고리 코드 목록 조회
     * GET /api/places/categories
     */
    @Operation(
        summary = "카테고리 코드 목록 조회",
        description = "Kakao Local API에서 사용 가능한 카테고리 코드와 한글 명칭을 조회합니다."
    )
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
     * GET /api/places/{placeId}
     */
    @Operation(
        summary = "장소 상세 조회",
        description = "데이터베이스에 저장된 장소의 상세 정보를 조회합니다."
    )
    @GetMapping("/{placeId}")
    public ResponseEntity<PlaceDetailResponseDto> getPlace(
        @Parameter(description = "장소 ID", required = true) @PathVariable Long placeId
    ) {
        log.info("장소 상세 조회: placeId={}", placeId);

        Place place = placeService.getPlaceById(placeId);

        PlaceDetailResponseDto response = PlaceDetailResponseDto.from(place);

        return ResponseEntity.ok(response);
    }
}
