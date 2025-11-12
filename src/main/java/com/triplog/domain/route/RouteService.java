package com.triplog.domain.route;

import com.triplog.domain.place.Place;
import com.triplog.domain.schedule.ScheduleItem;
import com.triplog.external.KakaoDirectionsClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 경로 계산 서비스 (당일치기 여행용)
 * Kakao Directions API를 사용하여 장소 간 이동 경로 계산
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RouteService {

    private final KakaoDirectionsClient directionsClient;

    // 당일치기 여행 경로 색상 (단일 색상)
    private static final String ROUTE_COLOR = "#FF6B6B";  // 빨강

    /**
     * 경로 색상 반환
     */
    public String getRouteColor() {
        return ROUTE_COLOR;
    }

    /**
     * 장소 간 경로 정보 계산
     *
     * @param scheduleItems 방문 순서대로 정렬된 장소 목록
     * @param priority 경로 우선순위 (RECOMMEND, TIME, DISTANCE)
     * @return 경로 정보 목록
     */
    public List<Map<String, Object>> calculateRoutes(List<ScheduleItem> scheduleItems, String priority) {
        List<Map<String, Object>> routes = new ArrayList<>();

        if (scheduleItems == null || scheduleItems.size() < 2) {
            return routes;
        }

        // 연속된 장소 간의 경로 계산
        for (int i = 0; i < scheduleItems.size() - 1; i++) {
            ScheduleItem from = scheduleItems.get(i);
            ScheduleItem to = scheduleItems.get(i + 1);

            Place fromPlace = from.getPlace();
            Place toPlace = to.getPlace();

            try {
                // Kakao Directions API 호출
                KakaoDirectionsClient.DirectionsResponse response = directionsClient.getDirections(
                    fromPlace.getLongitude().doubleValue(),  // 경도 (x)
                    fromPlace.getLatitude().doubleValue(),   // 위도 (y)
                    toPlace.getLongitude().doubleValue(),
                    toPlace.getLatitude().doubleValue(),
                    priority != null ? priority.toUpperCase() : "RECOMMEND"
                );

                if ("OK".equals(response.getStatus())) {
                    Map<String, Object> route = new LinkedHashMap<>();
                    route.put("from", from.getVisitOrder());
                    route.put("to", to.getVisitOrder());
                    route.put("fromPlaceId", fromPlace.getId());
                    route.put("toPlaceId", toPlace.getId());
                    route.put("fromPlaceName", fromPlace.getPlaceName());
                    route.put("toPlaceName", toPlace.getPlaceName());
                    route.put("distance", response.getDistanceText());
                    route.put("distanceMeters", response.getDistanceMeters());
                    route.put("duration", response.getDurationText());
                    route.put("durationSeconds", response.getDurationSeconds());
                    route.put("color", ROUTE_COLOR);  // 단일 색상
                    route.put("polyline", response.getPolyline());  // 좌표 배열

                    // 도로 정보 (선택)
                    if (response.getRoads() != null && !response.getRoads().isEmpty()) {
                        List<Map<String, Object>> roads = new ArrayList<>();
                        for (KakaoDirectionsClient.RoadInfo road : response.getRoads()) {
                            roads.add(Map.of(
                                "name", road.getName(),
                                "distance", road.getDistance(),
                                "duration", road.getDuration()
                            ));
                        }
                        route.put("roads", roads);
                    }

                    routes.add(route);

                    log.debug("경로 계산: {} -> {} = {} ({})",
                        fromPlace.getPlaceName(),
                        toPlace.getPlaceName(),
                        response.getDurationText(),
                        response.getDistanceText());

                } else {
                    log.warn("경로 계산 실패: {} -> {}, status={}",
                        fromPlace.getPlaceName(),
                        toPlace.getPlaceName(),
                        response.getStatus());
                }

            } catch (Exception e) {
                log.error("경로 계산 중 오류 발생: {} -> {}",
                    fromPlace.getPlaceName(),
                    toPlace.getPlaceName(), e);
            }
        }

        return routes;
    }

    /**
     * 총 이동 거리 및 시간 계산
     */
    public Map<String, Object> calculateTotalStats(List<Map<String, Object>> routes) {
        int totalDistanceMeters = 0;
        int totalDurationSeconds = 0;

        for (Map<String, Object> route : routes) {
            totalDistanceMeters += (Integer) route.getOrDefault("distanceMeters", 0);
            totalDurationSeconds += (Integer) route.getOrDefault("durationSeconds", 0);
        }

        double totalDistanceKm = totalDistanceMeters / 1000.0;
        String totalDistanceText = String.format("%.1f km", totalDistanceKm);

        int hours = totalDurationSeconds / 3600;
        int minutes = (totalDurationSeconds % 3600) / 60;

        String totalDurationText;
        if (hours > 0) {
            totalDurationText = String.format("%d시간 %d분", hours, minutes);
        } else if (minutes > 0) {
            totalDurationText = String.format("%d분", minutes);
        } else {
            totalDurationText = "1분 미만";
        }

        return Map.of(
            "totalDistance", totalDistanceText,
            "totalDistanceMeters", totalDistanceMeters,
            "totalDuration", totalDurationText,
            "totalDurationSeconds", totalDurationSeconds
        );
    }
}
