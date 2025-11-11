package com.triplog.domain.placeitem;

import com.triplog.domain.place.Place;
import com.triplog.domain.place.PlaceService;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * PlaceItem 서비스 (당일치기 여행 장소 관리)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceItemService {

    private final PlaceItemRepository placeItemRepository;
    private final TripRepository tripRepository;
    private final PlaceService placeService;

    /**
     * 장소 목록 조회 (방문 순서대로)
     */
    public List<Map<String, Object>> getPlaceItems(Long tripId) {
        Trip trip = getTripById(tripId);

        List<PlaceItem> placeItems = placeItemRepository.findByTripWithPlace(trip);

        return placeItems.stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }

    /**
     * 일정이 확정된 장소만 조회 (visitOrder가 있는 것)
     */
    public List<Map<String, Object>> getScheduledPlaceItems(Long tripId) {
        Trip trip = getTripById(tripId);

        List<PlaceItem> placeItems = placeItemRepository.findScheduledItems(trip);

        return placeItems.stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }

    /**
     * 특정 장소 조회
     */
    public Map<String, Object> getPlaceItem(Long tripId, Long placeItemId) {
        PlaceItem placeItem = getPlaceItemById(placeItemId);

        // 권한 확인
        if (!placeItem.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        return toDto(placeItem);
    }

    /**
     * 장소 추가
     */
    @Transactional
    public Map<String, Object> addPlaceItem(Long tripId, Long placeId, String userMemo) {
        Trip trip = getTripById(tripId);
        Place place = placeService.getPlaceById(placeId);

        // 중복 체크
        if (placeItemRepository.existsByTripAndPlace(trip, place)) {
            throw new IllegalStateException("이미 추가된 장소입니다");
        }

        // PlaceItem 생성 (visitOrder는 null, AI가 나중에 할당)
        PlaceItem placeItem = PlaceItem.builder()
            .trip(trip)
            .place(place)
            .visitOrder(null)  // AI가 일정 짜기 전에는 null
            .userMemo(userMemo)
            .isAiSuggested(false)
            .visitStatus(PlaceItem.VisitStatus.PLANNED)
            .build();

        PlaceItem saved = placeItemRepository.save(placeItem);

        log.info("장소 추가: tripId={}, placeId={}, placeName={}",
            tripId, place.getId(), place.getPlaceName());

        return toDto(saved);
    }

    /**
     * 장소 추가 (외부 Place ID로)
     */
    @Transactional
    public Map<String, Object> addPlaceItemByExternalId(Long tripId, String externalPlaceId,
                                                        String userMemo) {
        Trip trip = getTripById(tripId);
        Place place = placeService.getPlaceDetails(externalPlaceId);

        // 중복 체크
        if (placeItemRepository.existsByTripAndPlace(trip, place)) {
            throw new IllegalStateException("이미 추가된 장소입니다");
        }

        PlaceItem placeItem = PlaceItem.builder()
            .trip(trip)
            .place(place)
            .visitOrder(null)
            .userMemo(userMemo)
            .isAiSuggested(false)
            .visitStatus(PlaceItem.VisitStatus.PLANNED)
            .build();

        PlaceItem saved = placeItemRepository.save(placeItem);

        log.info("장소 추가 (외부 ID): tripId={}, externalPlaceId={}, placeName={}",
            tripId, externalPlaceId, place.getPlaceName());

        return toDto(saved);
    }

    /**
     * 메모 수정
     */
    @Transactional
    public Map<String, Object> updateMemo(Long tripId, Long placeItemId, String userMemo) {
        PlaceItem placeItem = getPlaceItemById(placeItemId);

        // 권한 확인
        if (!placeItem.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        placeItem.updateMemo(userMemo);

        log.info("메모 수정: placeItemId={}", placeItemId);

        return toDto(placeItem);
    }

    /**
     * 일정 정보 업데이트 (AI가 일정 짠 후)
     */
    @Transactional
    public Map<String, Object> updateSchedule(Long tripId, Long placeItemId,
                                              Integer visitOrder, LocalTime arrivalTime,
                                              Integer durationMinutes, String aiComment) {
        PlaceItem placeItem = getPlaceItemById(placeItemId);

        // 권한 확인
        if (!placeItem.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        placeItem.updateSchedule(visitOrder, arrivalTime, durationMinutes, aiComment);

        log.info("일정 정보 업데이트: placeItemId={}, visitOrder={}", placeItemId, visitOrder);

        return toDto(placeItem);
    }

    /**
     * 방문 순서 일괄 변경 (드래그 앤 드롭)
     */
    @Transactional
    public List<Map<String, Object>> updateVisitOrders(Long tripId, List<Long> placeItemIds) {
        Trip trip = getTripById(tripId);

        // 순서대로 visitOrder 할당
        for (int i = 0; i < placeItemIds.size(); i++) {
            Long placeItemId = placeItemIds.get(i);
            PlaceItem placeItem = getPlaceItemById(placeItemId);

            // 권한 확인
            if (!placeItem.getTrip().getId().equals(tripId)) {
                throw new IllegalArgumentException("권한이 없습니다: " + placeItemId);
            }

            placeItem.updateVisitOrder(i + 1);  // 1부터 시작
        }

        log.info("방문 순서 일괄 변경: tripId={}, count={}", tripId, placeItemIds.size());

        // 변경된 목록 반환
        return getPlaceItems(tripId);
    }

    /**
     * 방문 완료 처리
     */
    @Transactional
    public Map<String, Object> markAsVisited(Long tripId, Long placeItemId,
                                            LocalDateTime visitedAt, Float userRating,
                                            String userMemo) {
        PlaceItem placeItem = getPlaceItemById(placeItemId);

        // 권한 확인
        if (!placeItem.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        LocalDateTime actualVisitedAt = visitedAt != null ? visitedAt : LocalDateTime.now();

        placeItem.markAsVisited(actualVisitedAt, userRating, userMemo);

        log.info("방문 완료 처리: placeItemId={}, placeName={}",
            placeItemId, placeItem.getPlace().getPlaceName());

        return toDto(placeItem);
    }

    /**
     * 건너뛰기 처리
     */
    @Transactional
    public Map<String, Object> markAsSkipped(Long tripId, Long placeItemId) {
        PlaceItem placeItem = getPlaceItemById(placeItemId);

        // 권한 확인
        if (!placeItem.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        placeItem.markAsSkipped();

        log.info("건너뛰기 처리: placeItemId={}, placeName={}",
            placeItemId, placeItem.getPlace().getPlaceName());

        return toDto(placeItem);
    }

    /**
     * 장소 삭제
     */
    @Transactional
    public void deletePlaceItem(Long tripId, Long placeItemId) {
        PlaceItem placeItem = getPlaceItemById(placeItemId);

        // 권한 확인
        if (!placeItem.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        placeItemRepository.delete(placeItem);

        log.info("장소 삭제: placeItemId={}, placeName={}",
            placeItemId, placeItem.getPlace().getPlaceName());
    }

    /**
     * 통계 조회
     */
    public Map<String, Object> getStats(Long tripId) {
        Trip trip = getTripById(tripId);

        long total = placeItemRepository.countByTrip(trip);
        long scheduled = placeItemRepository.countScheduledItems(trip);
        long visited = placeItemRepository.countByTripAndVisitStatus(
            trip, PlaceItem.VisitStatus.VISITED);
        long skipped = placeItemRepository.countByTripAndVisitStatus(
            trip, PlaceItem.VisitStatus.SKIPPED);
        long planned = total - visited - skipped;

        return Map.of(
            "total", total,
            "scheduled", scheduled,  // visitOrder가 있는 것
            "planned", planned,
            "visited", visited,
            "skipped", skipped
        );
    }

    // ========== Helper Methods ==========

    /**
     * PlaceItem → DTO 변환
     */
    private Map<String, Object> toDto(PlaceItem item) {
        Map<String, Object> dto = new LinkedHashMap<>();

        dto.put("id", item.getId());
        dto.put("visitOrder", item.getVisitOrder());
        dto.put("arrivalTime", item.getArrivalTime() != null ?
            item.getArrivalTime().toString() : null);
        dto.put("durationMinutes", item.getDurationMinutes());
        dto.put("userMemo", item.getUserMemo());
        dto.put("isAiSuggested", item.getIsAiSuggested());
        dto.put("aiComment", item.getAiComment());
        dto.put("visitStatus", item.getVisitStatus().name());
        dto.put("visitedAt", item.getVisitedAt() != null ?
            item.getVisitedAt().toString() : null);
        dto.put("userRating", item.getUserRating());
        dto.put("createdAt", item.getCreatedAt().toString());

        // Place 정보
        Place place = item.getPlace();
        Map<String, Object> placeDto = new LinkedHashMap<>();
        placeDto.put("id", place.getId());
        placeDto.put("placeName", place.getPlaceName());
        placeDto.put("address", place.getAddress());
        placeDto.put("latitude", place.getLatitude());
        placeDto.put("longitude", place.getLongitude());
        placeDto.put("category", place.getCategory());
        placeDto.put("rating", place.getRating());
        placeDto.put("photoUrl", place.getPhotoUrl());

        dto.put("place", placeDto);

        return dto;
    }

    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }

    private PlaceItem getPlaceItemById(Long placeItemId) {
        return placeItemRepository.findById(placeItemId)
            .orElseThrow(() -> new IllegalArgumentException(
                "장소를 찾을 수 없습니다: " + placeItemId));
    }
}
