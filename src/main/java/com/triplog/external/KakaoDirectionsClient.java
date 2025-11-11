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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kakao Mobility Directions API 클라이언트
 * 두 지점 간 경로 안내 기능 제공
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KakaoDirectionsClient {

    @Value("${kakao.rest.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    private static final String DIRECTIONS_URL = "https://apis-navi.kakaomobility.com/v1/directions";

    /**
     * 두 지점 간 경로 정보 조회
     *
     * @param originX 출발지 경도
     * @param originY 출발지 위도
     * @param destX 도착지 경도
     * @param destY 도착지 위도
     * @param priority 경로 우선순위 (RECOMMEND, TIME, DISTANCE)
     * @return 경로 정보
     */
    public DirectionsResponse getDirections(Double originX, Double originY,
                                           Double destX, Double destY,
                                           String priority) {
        try {
            String origin = originX + "," + originY;
            String destination = destX + "," + destY;

            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(DIRECTIONS_URL)
                .queryParam("origin", origin)
                .queryParam("destination", destination);

            if (priority != null && !priority.isEmpty()) {
                builder.queryParam("priority", priority);
            }

            String url = builder.toUriString();

            log.debug("Kakao Directions API 호출: {} -> {}, priority={}",
                origin, destination, priority);

            HttpHeaders headers = createHeaders();
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                url, HttpMethod.GET, entity, Map.class
            );

            return parseDirectionsResponse(response.getBody());

        } catch (Exception e) {
            log.error("Kakao Directions API 호출 실패", e);
            return DirectionsResponse.builder()
                .status("ERROR")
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
    private DirectionsResponse parseDirectionsResponse(Map<String, Object> response) {
        List<Map<String, Object>> routes = (List<Map<String, Object>>) response.get("routes");

        if (routes == null || routes.isEmpty()) {
            return DirectionsResponse.builder()
                .status("NO_ROUTES")
                .build();
        }

        // 첫 번째 경로 사용
        Map<String, Object> route = routes.get(0);
        Map<String, Object> summary = (Map<String, Object>) route.get("summary");

        if (summary == null) {
            return DirectionsResponse.builder()
                .status("NO_SUMMARY")
                .build();
        }

        // 거리 및 시간
        Integer distanceMeters = (Integer) summary.get("distance");
        Integer durationSeconds = (Integer) summary.get("duration");

        // 거리 텍스트 변환
        String distanceText = formatDistance(distanceMeters);
        String durationText = formatDuration(durationSeconds);

        // 경로 좌표 추출 (polyline)
        List<Coordinate> polyline = extractPolyline(route);

        // 도로 정보 추출
        List<RoadInfo> roads = extractRoads(route);

        return DirectionsResponse.builder()
            .status("OK")
            .distanceMeters(distanceMeters)
            .distanceText(distanceText)
            .durationSeconds(durationSeconds)
            .durationText(durationText)
            .polyline(polyline)
            .roads(roads)
            .build();
    }

    /**
     * 경로 좌표 추출 (sections의 모든 road vertexes)
     */
    private List<Coordinate> extractPolyline(Map<String, Object> route) {
        List<Coordinate> coordinates = new ArrayList<>();

        List<Map<String, Object>> sections = (List<Map<String, Object>>) route.get("sections");
        if (sections == null) return coordinates;

        for (Map<String, Object> section : sections) {
            List<Map<String, Object>> roads = (List<Map<String, Object>>) section.get("roads");
            if (roads == null) continue;

            for (Map<String, Object> road : roads) {
                List<Double> vertexes = (List<Double>) road.get("vertexes");
                if (vertexes == null) continue;

                // vertexes는 [경도, 위도, 경도, 위도, ...] 형식
                for (int i = 0; i < vertexes.size(); i += 2) {
                    if (i + 1 < vertexes.size()) {
                        coordinates.add(Coordinate.builder()
                            .lng(vertexes.get(i))
                            .lat(vertexes.get(i + 1))
                            .build());
                    }
                }
            }
        }

        return coordinates;
    }

    /**
     * 도로 정보 추출
     */
    private List<RoadInfo> extractRoads(Map<String, Object> route) {
        List<RoadInfo> roadInfos = new ArrayList<>();

        List<Map<String, Object>> sections = (List<Map<String, Object>>) route.get("sections");
        if (sections == null) return roadInfos;

        for (Map<String, Object> section : sections) {
            List<Map<String, Object>> roads = (List<Map<String, Object>>) section.get("roads");
            if (roads == null) continue;

            for (Map<String, Object> road : roads) {
                String name = (String) road.get("name");
                Integer distance = (Integer) road.get("distance");
                Integer duration = (Integer) road.get("duration");

                if (name != null && !name.isEmpty()) {
                    roadInfos.add(RoadInfo.builder()
                        .name(name)
                        .distance(distance)
                        .duration(duration)
                        .build());
                }
            }
        }

        return roadInfos;
    }

    /**
     * 거리 포맷 (미터 → km/m)
     */
    private String formatDistance(Integer meters) {
        if (meters == null) return "0m";

        if (meters >= 1000) {
            double km = meters / 1000.0;
            return String.format("%.1f km", km);
        } else {
            return meters + " m";
        }
    }

    /**
     * 시간 포맷 (초 → 시간/분)
     */
    private String formatDuration(Integer seconds) {
        if (seconds == null) return "0분";

        int hours = seconds / 3600;
        int minutes = (seconds % 3600) / 60;

        if (hours > 0) {
            return String.format("%d시간 %d분", hours, minutes);
        } else if (minutes > 0) {
            return String.format("%d분", minutes);
        } else {
            return "1분 미만";
        }
    }

    // ========== DTO ==========

    /**
     * 경로 안내 응답
     */
    @lombok.Builder
    @Getter
    public static class DirectionsResponse {
        private String status;               // OK, ERROR, NO_ROUTES
        private Integer distanceMeters;      // 거리(미터)
        private String distanceText;         // 거리 텍스트
        private Integer durationSeconds;     // 시간(초)
        private String durationText;         // 시간 텍스트
        private List<Coordinate> polyline;   // 경로 좌표 배열
        private List<RoadInfo> roads;        // 도로 정보
    }

    /**
     * 좌표
     */
    @lombok.Builder
    @Getter
    public static class Coordinate {
        private Double lng;  // 경도 (x)
        private Double lat;  // 위도 (y)
    }

    /**
     * 도로 정보
     */
    @lombok.Builder
    @Getter
    public static class RoadInfo {
        private String name;       // 도로명
        private Integer distance;  // 거리(미터)
        private Integer duration;  // 시간(초)
    }

    /**
     * 경로 우선순위
     */
    public static class Priority {
        public static final String RECOMMEND = "RECOMMEND";  // 추천 (기본)
        public static final String TIME = "TIME";            // 최단 시간
        public static final String DISTANCE = "DISTANCE";    // 최단 거리
    }
}
