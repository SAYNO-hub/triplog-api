package com.triplog.domain.place;

import com.triplog.dto.PlaceDetailResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
@Slf4j
@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
@Tag(
        name = "Places",
        description = "여행 장소 검색 · 조회 API"
)
public class PlaceController {

    private final PlaceService placeService;

    /**
     * 장소 검색 (Kakao Local API - 키워드)
     * GET /api/places/search?keyword=강남역 카페&longitude=127.0276&latitude=37.4979
     */
    @Operation(
        summary = "장소 키워드 검색",
        description = """
            Kakao Local API를 사용하여 키워드로 장소를 검색합니다.

            **지도 검색 기능**
            - 사용자가 입력한 키워드로 장소를 검색합니다
            - 중심 좌표와 반경을 지정하면 해당 범위 내 장소를 우선 검색합니다
            - 검색 결과에서 장소를 선택해 위시리스트에 추가할 수 있습니다

            **파라미터:**
            - keyword: 검색 키워드 (예: "제주공항 근처 맛집")
            - longitude, latitude: 중심 좌표 (선택, 지도 중심점)
            - radius: 검색 반경 미터 (기본 5000m, 최대 20000m)
            - page, size: 페이지네이션
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "검색 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "keyword": "제주공항 근처 맛집",
                          "total": 3,
                          "results": [
                            {
                              "placeId": 201,
                              "externalPlaceId": "kakao-98765",
                              "placeName": "연동고기국수",
                              "address": "제주 제주시 연동 261-25",
                              "latitude": 33.4889,
                              "longitude": 126.4954,
                              "category": "식당"
                            },
                            {
                              "placeId": 202,
                              "placeName": "제주김만복 본점",
                              "address": "제주 제주시 오라로 41",
                              "latitude": 33.5053,
                              "longitude": 126.4951,
                              "category": "한식"
                            }
                          ]
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (키워드 누락)")
    })
    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchPlaces(
        @Parameter(description = "검색 키워드", required = true, example = "제주공항 근처 맛집") @RequestParam String keyword,
        @Parameter(description = "중심 경도", example = "126.4819") @RequestParam(required = false) Double longitude,
        @Parameter(description = "중심 위도", example = "33.4996") @RequestParam(required = false) Double latitude,
        @Parameter(description = "검색 반경(미터, 최대 20000)", example = "5000") @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @Parameter(description = "페이지 번호", example = "1") @RequestParam(required = false, defaultValue = "1") Integer page,
        @Parameter(description = "페이지 크기", example = "15") @RequestParam(required = false, defaultValue = "15") Integer size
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
     */
    @Operation(
        summary = "카테고리별 장소 검색",
        description = """
            특정 위치 주변의 카테고리별 장소를 검색합니다.

            **지도 카테고리 필터 기능**
            - 지도에서 특정 카테고리(음식점, 카페, 관광명소 등)를 선택하여 검색합니다
            - 중심 좌표 기준으로 반경 내 장소를 검색합니다
            - 결과를 지도 마커로 표시할 수 있습니다

            **카테고리 코드:**
            - FD6: 음식점
            - CE7: 카페
            - AT4: 관광명소
            - AD5: 숙박
            - CT1: 문화시설
            - MT1: 대형마트
            - CS2: 편의점
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "검색 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "category": "FD6",
                          "total": 10,
                          "results": [
                            {
                              "placeId": 301,
                              "placeName": "성산일출봉 맛집",
                              "address": "제주 서귀포시 성산읍...",
                              "latitude": 33.4583,
                              "longitude": 126.9425,
                              "category": "음식점"
                            }
                          ]
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (카테고리 또는 좌표 누락)")
    })
    @GetMapping("/search/category")
    public ResponseEntity<Map<String, Object>> searchPlacesByCategory(
        @Parameter(description = "카테고리 코드 (FD6:음식점, CE7:카페, AT4:관광명소)", required = true, example = "FD6") @RequestParam String category,
        @Parameter(description = "중심 경도", required = true, example = "126.4819") @RequestParam Double longitude,
        @Parameter(description = "중심 위도", required = true, example = "33.4996") @RequestParam Double latitude,
        @Parameter(description = "검색 반경(미터)", example = "5000") @RequestParam(required = false, defaultValue = "5000") Integer radius,
        @Parameter(description = "페이지 번호", example = "1") @RequestParam(required = false, defaultValue = "1") Integer page,
        @Parameter(description = "페이지 크기", example = "15") @RequestParam(required = false, defaultValue = "15") Integer size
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
        summary = "카테고리 목록 조회",
        description = """
            사용 가능한 모든 카테고리 코드와 이름을 조회합니다.

            - 지도 필터 UI에 표시할 카테고리 목록을 가져옵니다
            - 각 코드는 Kakao Local API의 카테고리 코드입니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "카테고리 목록 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "categories": {
                            "FD6": "음식점",
                            "CE7": "카페",
                            "AT4": "관광명소",
                            "AD5": "숙박",
                            "CT1": "문화시설",
                            "MT1": "대형마트",
                            "CS2": "편의점",
                            "PK6": "주차장",
                            "SW8": "지하철역",
                            "BK9": "은행"
                          }
                        }
                        """
                )
            )
        )
    })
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
        summary = "장소 상세 정보 조회",
        description = """
            특정 장소의 상세 정보를 조회합니다.

            **장소 상세 페이지**
            - 장소의 모든 정보(주소, 좌표, 카테고리, 연락처 등)를 가져옵니다
            - 위시리스트나 일정에 장소를 추가하기 전 상세 정보를 확인할 때 사용합니다
            - 영업 시간, 평점, 이미지 등의 추가 정보가 포함됩니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "장소 상세 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "placeId": 100,
                          "externalPlaceId": "kakao-12345",
                          "placeName": "제주오설록 티뮤지엄",
                          "address": "제주 서귀포시 안덕면 신화역사로 15",
                          "latitude": 33.3049,
                          "longitude": 126.2891,
                          "category": "카페",
                          "imageUrl": "https://example.com/image.jpg",
                          "phone": "064-794-5312",
                          "rating": 4.5
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "장소를 찾을 수 없음")
    })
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
