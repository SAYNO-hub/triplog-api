package com.triplog.external;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kakao Local API 클라이언트
 * 장소 검색 기능 제공
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KakaoLocalClient {

    @Value("${kakao.rest.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    private static final String KEYWORD_SEARCH_URL = "https://dapi.kakao.com/v2/local/search/keyword.json";
    private static final String CATEGORY_SEARCH_URL = "https://dapi.kakao.com/v2/local/search/category.json";

    /**
     * 키워드로 장소 검색
     *
     * @param keyword 검색 키워드 (예: "강남역 카페")
     * @param x 중심 경도 (선택)
     * @param y 중심 위도 (선택)
     * @param radius 검색 반경(m), 0~20000 (선택)
     * @param page 페이지 번호 (1~45)
     * @param size 한 페이지 결과 수 (1~15)
     * @return 검색 결과
     */
    public SearchResponse searchByKeyword(String keyword, Double x, Double y,
                                         Integer radius, Integer page, Integer size) {
        try {
            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(KEYWORD_SEARCH_URL)
                .queryParam("query", keyword);

            if (x != null && y != null) {
                builder.queryParam("x", x);
                builder.queryParam("y", y);
            }
            if (radius != null) {
                builder.queryParam("radius", radius);
            }
            if (page != null) {
                builder.queryParam("page", page);
            }
            if (size != null) {
                builder.queryParam("size", size);
            }

            URI uri = builder.build().encode().toUri();

            log.debug("Kakao Local 키워드 검색: keyword={}, URI={}", keyword, uri);

            HttpHeaders headers = createHeaders();
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                uri, HttpMethod.GET, entity, Map.class
            );

            return parseSearchResponse(response.getBody());

        } catch (Exception e) {
            log.error("Kakao Local API 키워드 검색 실패: keyword={}", keyword, e);
            return SearchResponse.builder()
                .documents(new ArrayList<>())
                .build();
        }
    }

    /**
     * 카테고리로 장소 검색
     *
     * @param category 카테고리 코드 (예: FD6-음식점, CE7-카페, AT4-관광명소)
     * @param x 중심 경도 (필수)
     * @param y 중심 위도 (필수)
     * @param radius 검색 반경(m), 0~20000
     * @param page 페이지 번호
     * @param size 한 페이지 결과 수
     * @return 검색 결과
     */
    public SearchResponse searchByCategory(String category, Double x, Double y,
                                          Integer radius, Integer page, Integer size) {
        try {
            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(CATEGORY_SEARCH_URL)
                .queryParam("category_group_code", category)
                .queryParam("x", x)
                .queryParam("y", y);

            if (radius != null) {
                builder.queryParam("radius", radius);
            }
            if (page != null) {
                builder.queryParam("page", page);
            }
            if (size != null) {
                builder.queryParam("size", size);
            }

            URI uri = builder.build().encode().toUri();

            log.debug("Kakao Local 카테고리 검색: category={}, URI={}", category, uri);

            HttpHeaders headers = createHeaders();
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                uri, HttpMethod.GET, entity, Map.class
            );

            return parseSearchResponse(response.getBody());

        } catch (Exception e) {
            log.error("Kakao Local API 카테고리 검색 실패: category={}", category, e);
            return SearchResponse.builder()
                .documents(new ArrayList<>())
                .build();
        }
    }

    /**
     * HTTP 헤더 생성
     */
    private HttpHeaders createHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "KakaoAK " + apiKey);
        return headers;
    }

    /**
     * 응답 파싱
     */
    private SearchResponse parseSearchResponse(Map<String, Object> response) {
        List<Map<String, Object>> documents = (List<Map<String, Object>>) response.get("documents");
        Map<String, Object> meta = (Map<String, Object>) response.get("meta");

        List<PlaceDocument> places = new ArrayList<>();

        if (documents != null) {
            for (Map<String, Object> doc : documents) {
                places.add(PlaceDocument.builder()
                    .id((String) doc.get("id"))
                    .placeName((String) doc.get("place_name"))
                    .categoryName((String) doc.get("category_name"))
                    .addressName((String) doc.get("address_name"))
                    .roadAddressName((String) doc.get("road_address_name"))
                    .x((String) doc.get("x"))  // 경도
                    .y((String) doc.get("y"))  // 위도
                    .phone((String) doc.get("phone"))
                    .placeUrl((String) doc.get("place_url"))
                    .distance((String) doc.get("distance"))
                    .build());
            }
        }

        Integer totalCount = meta != null ? (Integer) meta.get("total_count") : 0;
        Boolean isEnd = meta != null ? (Boolean) meta.get("is_end") : true;

        return SearchResponse.builder()
            .documents(places)
            .totalCount(totalCount)
            .isEnd(isEnd)
            .build();
    }

    // ========== DTO ==========

    /**
     * 검색 응답
     */
    @lombok.Builder
    @Getter
    public static class SearchResponse {
        private List<PlaceDocument> documents;
        private Integer totalCount;
        private Boolean isEnd;
    }

    /**
     * 장소 정보
     */
    @lombok.Builder
    @Getter
    public static class PlaceDocument {
        private String id;                  // 장소 ID
        private String placeName;           // 장소명
        private String categoryName;        // 카테고리명 (대>중>소)
        private String addressName;         // 지번 주소
        private String roadAddressName;     // 도로명 주소
        private String x;                   // 경도 (longitude)
        private String y;                   // 위도 (latitude)
        private String phone;               // 전화번호
        private String placeUrl;            // 장소 상세 URL
        private String distance;            // 중심좌표까지의 거리(m)
    }

    /**
     * 카테고리 코드
     * 참고: https://developers.kakao.com/docs/latest/ko/local/dev-guide#search-by-category
     */
    public static class CategoryCode {
        public static final String MART = "MT1";           // 대형마트
        public static final String CONVENIENCE = "CS2";    // 편의점
        public static final String KINDERGARTEN = "PS3";   // 어린이집, 유치원
        public static final String SCHOOL = "SC4";         // 학교
        public static final String ACADEMY = "AC5";        // 학원
        public static final String PARKING = "PK6";        // 주차장
        public static final String GAS_STATION = "OL7";    // 주유소, 충전소
        public static final String SUBWAY = "SW8";         // 지하철역
        public static final String BANK = "BK9";           // 은행
        public static final String CULTURE = "CT1";        // 문화시설
        public static final String BROKER = "AG2";         // 중개업소
        public static final String PUBLIC = "PO3";         // 공공기관
        public static final String ATTRACTION = "AT4";     // 관광명소
        public static final String ACCOMMODATION = "AD5";  // 숙박
        public static final String RESTAURANT = "FD6";     // 음식점
        public static final String CAFE = "CE7";           // 카페
        public static final String HOSPITAL = "HP8";       // 병원
        public static final String PHARMACY = "PM9";       // 약국
    }
}
