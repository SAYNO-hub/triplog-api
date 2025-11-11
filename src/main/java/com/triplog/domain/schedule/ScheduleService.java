package com.triplog.domain.schedule;

import com.triplog.domain.place.Place;
import com.triplog.domain.placeitem.PlaceItem;
import com.triplog.domain.placeitem.PlaceItemRepository;
import com.triplog.domain.route.RouteService;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 일정 조회 서비스 (당일치기 여행용)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScheduleService {

    private final PlaceItemRepository placeItemRepository;
    private final TripRepository tripRepository;
    private final RouteService routeService;

    /**
     * 일정 전체 조회
     */
    public Map<String, Object> getSchedule(Long tripId) {
        Trip trip = getTripById(tripId);

        // 일정이 확정된 장소만 조회 (visitOrder가 있는 것)
        List<PlaceItem> placeItems = placeItemRepository.findScheduledItems(trip);

        List<Map<String, Object>> places = placeItems.stream()
            .map(this::toPlaceDto)
            .collect(Collectors.toList());

        return Map.of(
            "tripId", tripId,
            "title", trip.getTitle(),
            "destination", trip.getDestination(),
            "travelDate", trip.getStartDate().toString(),
            "totalPlaces", places.size(),
            "places", places
        );
    }

    /**
     * 경로 정보 조회 (지도 표시용)
     */
    public Map<String, Object> getRoutes(Long tripId, String priority) {
        Trip trip = getTripById(tripId);
        String mode = priority != null ? priority.toUpperCase() : "RECOMMEND";

        // 일정이 확정된 장소만 조회
        List<PlaceItem> placeItems = placeItemRepository.findScheduledItems(trip);

        if (placeItems.isEmpty()) {
            return Map.of(
                "tripId", tripId,
                "places", List.of(),
                "routes", List.of(),
                "message", "일정이 없습니다"
            );
        }

        // 장소 목록
        List<Map<String, Object>> places = placeItems.stream()
            .map(this::toPlaceDto)
            .collect(Collectors.toList());

        // 경로 계산 (Kakao Directions API)
        List<Map<String, Object>> routes = routeService.calculateRoutes(placeItems, mode);

        // 통계
        Map<String, Object> stats = routeService.calculateTotalStats(routes);

        return Map.of(
            "tripId", tripId,
            "title", trip.getTitle(),
            "destination", trip.getDestination(),
            "travelDate", trip.getStartDate().toString(),
            "priority", mode,
            "color", routeService.getRouteColor(),  // 단일 색상
            "places", places,
            "routes", routes,  // polyline 포함
            "totalDistance", stats.get("totalDistance"),
            "totalDuration", stats.get("totalDuration")
        );
    }

    /**
     * 일정 통계
     */
    public Map<String, Object> getStats(Long tripId) {
        Trip trip = getTripById(tripId);

        long totalPlaces = placeItemRepository.countByTrip(trip);
        long scheduledPlaces = placeItemRepository.countScheduledItems(trip);

        List<PlaceItem> items = placeItemRepository.findByTripOrderByVisitOrder(trip);

        // 카테고리별 통계 (일정이 확정된 것만)
        Map<String, Long> categoryCounts = items.stream()
            .filter(item -> item.getVisitOrder() != null)
            .collect(Collectors.groupingBy(
                item -> item.getPlace().getCategory(),
                Collectors.counting()
            ));

        return Map.of(
            "totalPlaces", totalPlaces,
            "scheduledPlaces", scheduledPlaces,
            "categoryBreakdown", categoryCounts
        );
    }

    // ========== Helper Methods ==========

    /**
     * PlaceItem → DTO 변환
     */
    private Map<String, Object> toPlaceDto(PlaceItem item) {
        Map<String, Object> dto = new LinkedHashMap<>();
        Place place = item.getPlace();

        dto.put("placeItemId", item.getId());
        dto.put("visitOrder", item.getVisitOrder());
        dto.put("arrivalTime", item.getArrivalTime() != null ?
            item.getArrivalTime().toString() : null);
        dto.put("durationMinutes", item.getDurationMinutes());
        dto.put("aiComment", item.getAiComment());
        dto.put("userMemo", item.getUserMemo());
        dto.put("isAiSuggested", item.getIsAiSuggested());

        // Place 정보
        dto.put("placeId", place.getId());
        dto.put("placeName", place.getPlaceName());
        dto.put("latitude", place.getLatitude());
        dto.put("longitude", place.getLongitude());
        dto.put("category", place.getCategory());
        dto.put("address", place.getAddress());
        dto.put("rating", place.getRating());
        dto.put("photoUrl", place.getPhotoUrl());

        return dto;
    }

    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }
}
