package com.triplog.domain.place;

import com.triplog.dto.PlaceSearchRequest;
import com.triplog.dto.PlaceSearchResponse;
import com.triplog.external.GooglePlacesClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceService {

    private final PlaceRepository placeRepository;
    private final GooglePlacesClient googlePlacesClient;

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
}
