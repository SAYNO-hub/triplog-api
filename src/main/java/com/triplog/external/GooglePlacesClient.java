package com.triplog.external;

import com.triplog.dto.PlaceSearchRequest;
import com.triplog.dto.PlaceSearchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class GooglePlacesClient {

    @Value("${google.places.api.key:YOUR_API_KEY}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    private static final String PLACE_SEARCH_URL = "https://maps.googleapis.com/maps/api/place/nearbysearch/json";
    private static final String PLACE_DETAILS_URL = "https://maps.googleapis.com/maps/api/place/details/json";
    private static final String TEXT_SEARCH_URL = "https://maps.googleapis.com/maps/api/place/textsearch/json";

    /**
     * 장소 검색 (텍스트 기반)
     */
    public PlaceSearchResponse searchPlaces(PlaceSearchRequest request) {
        try {
            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(TEXT_SEARCH_URL)
                .queryParam("query", request.getQuery())
                .queryParam("key", apiKey);

            // 위치 기반 검색
            if (request.getLatitude() != null && request.getLongitude() != null) {
                String location = request.getLatitude() + "," + request.getLongitude();
                builder.queryParam("location", location);

                int radius = request.getRadius() != null ? request.getRadius() : 5000;
                builder.queryParam("radius", radius);
            }

            // 타입 필터
            if (request.getType() != null) {
                builder.queryParam("type", request.getType());
            }

            String url = builder.toUriString();
            log.info("Google Places API 호출: {}", url);

            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            return parseSearchResponse(response, request);

        } catch (Exception e) {
            log.error("Google Places API 호출 실패", e);
            return PlaceSearchResponse.builder()
                .results(new ArrayList<>())
                .build();
        }
    }

    /**
     * 장소 상세 정보 조회
     */
    public Map<String, Object> getPlaceDetails(String placeId) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(PLACE_DETAILS_URL)
                .queryParam("place_id", placeId)
                .queryParam("key", apiKey)
                .queryParam("fields", "name,formatted_address,geometry,rating," +
                    "formatted_phone_number,opening_hours,photos,types")
                .toUriString();

            log.info("Google Place Details API 호출: place_id={}", placeId);

            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            if ("OK".equals(response.get("status"))) {
                return (Map<String, Object>) response.get("result");
            }

            return null;

        } catch (Exception e) {
            log.error("Google Place Details API 호출 실패: place_id={}", placeId, e);
            return null;
        }
    }

    /**
     * 검색 응답 파싱
     */
    private PlaceSearchResponse parseSearchResponse(Map<String, Object> response,
                                                     PlaceSearchRequest request) {
        List<PlaceSearchResponse.PlaceResult> results = new ArrayList<>();

        if (!"OK".equals(response.get("status"))) {
            log.warn("Google Places API 응답 상태: {}", response.get("status"));
            return PlaceSearchResponse.builder().results(results).build();
        }

        List<Map<String, Object>> places = (List<Map<String, Object>>) response.get("results");

        if (places == null) {
            return PlaceSearchResponse.builder().results(results).build();
        }

        int maxResults = request.getMaxResults() != null ? request.getMaxResults() : 20;
        int count = 0;

        for (Map<String, Object> place : places) {
            if (count >= maxResults) break;

            try {
                Map<String, Object> geometry = (Map<String, Object>) place.get("geometry");
                Map<String, Object> location = (Map<String, Object>) geometry.get("location");

                BigDecimal lat = BigDecimal.valueOf((Double) location.get("lat"));
                BigDecimal lng = BigDecimal.valueOf((Double) location.get("lng"));

                // 거리 계산
                Double distance = null;
                if (request.getLatitude() != null && request.getLongitude() != null) {
                    distance = calculateDistance(
                        request.getLatitude().doubleValue(),
                        request.getLongitude().doubleValue(),
                        lat.doubleValue(),
                        lng.doubleValue()
                    );
                }

                // 사진 URL
                String photoUrl = null;
                List<Map<String, Object>> photos = (List<Map<String, Object>>) place.get("photos");
                if (photos != null && !photos.isEmpty()) {
                    String photoReference = (String) photos.get(0).get("photo_reference");
                    photoUrl = String.format(
                        "https://maps.googleapis.com/maps/api/place/photo?maxwidth=400&photoreference=%s&key=%s",
                        photoReference, apiKey
                    );
                }

                // 카테고리 (types의 첫 번째 항목)
                List<String> types = (List<String>) place.get("types");
                String category = types != null && !types.isEmpty() ?
                    translateType(types.get(0)) : "기타";

                PlaceSearchResponse.PlaceResult result = PlaceSearchResponse.PlaceResult.builder()
                    .externalPlaceId((String) place.get("place_id"))
                    .placeName((String) place.get("name"))
                    .address((String) place.get("formatted_address"))
                    .latitude(lat)
                    .longitude(lng)
                    .category(category)
                    .rating(place.get("rating") != null ?
                        ((Number) place.get("rating")).floatValue() : null)
                    .photoUrl(photoUrl)
                    .distance(distance)
                    .isInPlaceItem(false)  // Service에서 설정
                    .build();

                results.add(result);
                count++;

            } catch (Exception e) {
                log.warn("장소 파싱 실패", e);
                continue;
            }
        }

        return PlaceSearchResponse.builder()
            .results(results)
            .build();
    }

    /**
     * 두 지점 간 거리 계산 (Haversine formula)
     */
    private Double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371; // 지구 반지름 (km)

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return R * c;
    }

    /**
     * Google Places type을 한글 카테고리로 변환
     */
    private String translateType(String type) {
        return switch (type) {
            case "restaurant", "food" -> "맛집";
            case "cafe" -> "카페";
            case "tourist_attraction", "museum", "park" -> "관광지";
            case "shopping_mall", "store" -> "쇼핑";
            case "lodging", "hotel" -> "숙박";
            case "bar", "night_club" -> "나이트라이프";
            default -> "기타";
        };
    }
}
