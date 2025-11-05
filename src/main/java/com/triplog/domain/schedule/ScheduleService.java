package com.triplog.domain.schedule;

import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScheduleService {

    private final ScheduleItemRepository scheduleItemRepository;
    private final TripRepository tripRepository;

    /**
     * 일정 타임라인 조회 (일차별)
     */
    public Map<String, Object> getScheduleTimeline(Long tripId, Integer dayNumber) {
        Trip trip = getTripById(tripId);

        List<ScheduleItem> scheduleItems;

        if (dayNumber != null) {
            // 특정 일차만 조회
            scheduleItems = scheduleItemRepository
                .findByTripAndDayNumberOrderByVisitOrderAsc(trip, dayNumber);
        } else {
            // 전체 조회
            scheduleItems = scheduleItemRepository.findByTripWithDetails(trip);
        }

        // 일차별로 그룹핑
        Map<Integer, List<ScheduleItem>> groupedByDay = scheduleItems.stream()
            .collect(Collectors.groupingBy(
                ScheduleItem::getDayNumber,
                LinkedHashMap::new,
                Collectors.toList()
            ));

        // 응답 형식으로 변환
        List<Map<String, Object>> timeline = new ArrayList<>();

        for (Map.Entry<Integer, List<ScheduleItem>> entry : groupedByDay.entrySet()) {
            Integer day = entry.getKey();
            List<ScheduleItem> items = entry.getValue();

            List<Map<String, Object>> places = items.stream()
                .map(this::toScheduleItemDto)
                .collect(Collectors.toList());

            timeline.add(Map.of(
                "dayNumber", day,
                "date", trip.getStartDate().plusDays(day - 1).toString(),
                "totalPlaces", items.size(),
                "items", places
            ));
        }

        return Map.of(
            "tripId", tripId,
            "title", trip.getTitle(),
            "destination", trip.getDestination(),
            "totalDays", timeline.size(),
            "schedule", timeline
        );
    }

    /**
     * 일정 통계
     */
    public Map<String, Object> getScheduleStats(Long tripId) {
        Trip trip = getTripById(tripId);

        long totalPlaces = scheduleItemRepository.countByTrip(trip);

        List<ScheduleItem> items = scheduleItemRepository
            .findByTripOrderByDayNumberAscVisitOrderAsc(trip);

        // 일차별 통계
        Map<Integer, Long> placesPerDay = items.stream()
            .collect(Collectors.groupingBy(
                ScheduleItem::getDayNumber,
                Collectors.counting()
            ));

        // 카테고리별 통계
        Map<String, Long> categoryCounts = items.stream()
            .collect(Collectors.groupingBy(
                item -> item.getWishlist().getPlace().getCategory(),
                Collectors.counting()
            ));

        return Map.of(
            "totalPlaces", totalPlaces,
            "placesPerDay", placesPerDay,
            "categoryBreakdown", categoryCounts
        );
    }

    // Helper methods

    private Map<String, Object> toScheduleItemDto(ScheduleItem item) {
        Map<String, Object> dto = new LinkedHashMap<>();

        dto.put("id", item.getId());
        dto.put("visitOrder", item.getVisitOrder());

        // Place 정보
        Map<String, Object> place = new LinkedHashMap<>();
        place.put("id", item.getWishlist().getPlace().getId());
        place.put("placeName", item.getWishlist().getPlace().getPlaceName());
        place.put("address", item.getWishlist().getPlace().getAddress());
        place.put("latitude", item.getWishlist().getPlace().getLatitude());
        place.put("longitude", item.getWishlist().getPlace().getLongitude());
        place.put("category", item.getWishlist().getPlace().getCategory());
        place.put("rating", item.getWishlist().getPlace().getRating());
        place.put("photoUrl", item.getWishlist().getPlace().getPhotoUrl());

        dto.put("place", place);

        // 스케줄 정보
        dto.put("arrivalTime", item.getArrivalTime() != null ?
            item.getArrivalTime().toString() : null);
        dto.put("durationMinutes", item.getDurationMinutes());
        dto.put("aiComment", item.getAiComment());

        // 위시리스트 정보
        dto.put("isAiSuggested", item.getWishlist().getIsAiSuggested());
        dto.put("userMemo", item.getWishlist().getUserMemo());

        return dto;
    }

    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }
}
