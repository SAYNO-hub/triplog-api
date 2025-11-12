package com.triplog.domain.place;

import com.triplog.dto.PlaceSearchRequest;
import com.triplog.dto.PlaceSearchResponse;
import com.triplog.external.GooglePlacesClient;
import com.triplog.external.KakaoLocalClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceService {

    private final PlaceRepository placeRepository;
    private final GooglePlacesClient googlePlacesClient;
    private final KakaoLocalClient kakaoLocalClient;

    /**
     * 장소 검색
     */
    public PlaceSearchResponse searchPlaces(PlaceSearchRequest request) {
        PlaceSearchResponse response = googlePlacesClient.searchPlaces(request);

        // DB에 저장된 Place와 매핑
        response.getResults().forEach(result -> {
            placeRepository.findByExternalPlaceId(result.getExternalPlaceId())
                .ifPresent(place -> result.setPlaceId(place.getId()));
        });

        return response;
    }

    /**
     * 장소 상세 조회 (DB 우선, 없으면 Google API)
     */
    public Place getPlaceDetails(String externalPlaceId) {
        return placeRepository.findByExternalPlaceId(externalPlaceId)
            .orElseGet(() -> fetchAndSavePlace(externalPlaceId));
    }

    /**
     * Google API에서 장소 정보 가져와서 저장
     */
    @Transactional
    public Place fetchAndSavePlace(String externalPlaceId) {
        Map<String, Object> details = googlePlacesClient.getPlaceDetails(externalPlaceId);

        if (details == null) {
            throw new IllegalArgumentException("장소를 찾을 수 없습니다: " + externalPlaceId);
        }

        // Geometry 파싱
        Map<String, Object> geometry = (Map<String, Object>) details.get("geometry");
        Map<String, Object> location = (Map<String, Object>) geometry.get("location");

        BigDecimal lat = BigDecimal.valueOf((Double) location.get("lat"));
        BigDecimal lng = BigDecimal.valueOf((Double) location.get("lng"));

        // 사진 URL
        String photoUrl = null;
        if (details.get("photos") != null) {
            // 첫 번째 사진 사용
            // 실제 구현은 GooglePlacesClient의 로직 재사용
        }

        // Opening hours
        String openingHours = null;
        if (details.get("opening_hours") != null) {
            Map<String, Object> hours = (Map<String, Object>) details.get("opening_hours");
            openingHours = (String) hours.get("weekday_text");
        }

        // Category
        String category = "기타";
        if (details.get("types") != null) {
            java.util.List<String> types = (java.util.List<String>) details.get("types");
            if (!types.isEmpty()) {
                category = types.get(0);
            }
        }

        Place place = Place.builder()
            .externalPlaceId(externalPlaceId)
            .placeName((String) details.get("name"))
            .address((String) details.get("formatted_address"))
            .latitude(lat)
            .longitude(lng)
            .category(category)
            .phone((String) details.get("formatted_phone_number"))
            .rating(details.get("rating") != null ?
                ((Number) details.get("rating")).floatValue() : null)
            .photoUrl(photoUrl)
            .openingHours(openingHours)
            .build();

        return placeRepository.save(place);
    }

    /**
     * Place ID로 조회
     */
    public Place getPlaceById(Long placeId) {
        return placeRepository.findById(placeId)
            .orElseThrow(() -> new IllegalArgumentException("장소를 찾을 수 없습니다: " + placeId));
    }

    /**
     * Kakao Local API로 키워드 검색
     */
    public List<Map<String, Object>> searchPlacesByKakao(String keyword, Double longitude,
                                                         Double latitude, Integer radius,
                                                         Integer page, Integer size) {
        log.info("Kakao 장소 검색: keyword={}, x={}, y={}", keyword, longitude, latitude);

        KakaoLocalClient.SearchResponse response = kakaoLocalClient.searchByKeyword(
            keyword, longitude, latitude, radius, page, size
        );

        return response.getDocuments().stream()
            .map(this::convertKakaoDocumentToDto)
            .collect(Collectors.toList());
    }

    /**
     * Kakao Local API로 카테고리 검색
     */
    public List<Map<String, Object>> searchPlacesByCategory(String category, Double longitude,
                                                            Double latitude, Integer radius,
                                                            Integer page, Integer size) {
        log.info("Kakao 카테고리 검색: category={}, x={}, y={}", category, longitude, latitude);

        KakaoLocalClient.SearchResponse response = kakaoLocalClient.searchByCategory(
            category, longitude, latitude, radius, page, size
        );

        return response.getDocuments().stream()
            .map(this::convertKakaoDocumentToDto)
            .collect(Collectors.toList());
    }

    /**
     * Kakao API에서 장소 정보 가져와서 저장
     */
    @Transactional
    public Place fetchAndSavePlaceFromKakao(String kakaoPlaceId, KakaoLocalClient.PlaceDocument document) {
        // 이미 DB에 있는지 확인 (Kakao ID로)
        return placeRepository.findByExternalPlaceId(kakaoPlaceId)
            .orElseGet(() -> {
                // 좌표 필수 체크
                if (document.getY() == null || document.getX() == null) {
                    throw new IllegalArgumentException("장소 좌표 정보가 없습니다: " + document.getPlaceName());
                }

                // 카테고리 간략화
                String category = parseKakaoCategory(document.getCategoryName());

                Place place = Place.builder()
                    .externalPlaceId(kakaoPlaceId)
                    .placeName(document.getPlaceName())
                    .address(document.getAddressName())
                    .latitude(new BigDecimal(document.getY()))
                    .longitude(new BigDecimal(document.getX()))
                    .category(category)
                    .phone(document.getPhone())
                    .build();

                Place saved = placeRepository.save(place);
                log.info("Kakao 장소 저장: id={}, name={}", saved.getId(), saved.getPlaceName());
                return saved;
            });
    }

    // ========== Helper Methods ==========

    /**
     * Kakao Document → DTO 변환
     */
    private Map<String, Object> convertKakaoDocumentToDto(KakaoLocalClient.PlaceDocument doc) {
        // DB에 해당 장소가 있는지 확인
        Long placeId = placeRepository.findByExternalPlaceId(doc.getId())
            .map(Place::getId)
            .orElse(null);

        Map<String, Object> result = new HashMap<>();
        result.put("externalPlaceId", doc.getId());
        result.put("placeId", placeId != null ? placeId : "");
        result.put("placeName", doc.getPlaceName());
        result.put("category", parseKakaoCategory(doc.getCategoryName()));
        result.put("categoryFull", doc.getCategoryName() != null ? doc.getCategoryName() : "");
        result.put("address", doc.getAddressName() != null ? doc.getAddressName() : "");
        result.put("roadAddress", doc.getRoadAddressName() != null ? doc.getRoadAddressName() : "");
        result.put("latitude", doc.getY() != null ? Double.parseDouble(doc.getY()) : null);
        result.put("longitude", doc.getX() != null ? Double.parseDouble(doc.getX()) : null);
        result.put("phone", doc.getPhone() != null ? doc.getPhone() : "");
        result.put("placeUrl", doc.getPlaceUrl() != null ? doc.getPlaceUrl() : "");
        result.put("distance", doc.getDistance() != null ? doc.getDistance() + "m" : "");

        return result;
    }

    /**
     * Kakao 카테고리명 파싱 (대>중>소 → 소분류만 추출)
     */
    private String parseKakaoCategory(String categoryName) {
        if (categoryName == null || categoryName.isEmpty()) {
            return "기타";
        }

        // "음식점 > 한식 > 백반, 가정식" → "백반, 가정식"
        String[] parts = categoryName.split(" > ");
        String lastCategory = parts[parts.length - 1];

        // 대분류 한글 변환
        if (categoryName.contains("음식점")) return "맛집";
        if (categoryName.contains("카페")) return "카페";
        if (categoryName.contains("관광명소")) return "관광지";
        if (categoryName.contains("문화시설")) return "문화시설";
        if (categoryName.contains("숙박")) return "숙박";

        return lastCategory;
    }
}
