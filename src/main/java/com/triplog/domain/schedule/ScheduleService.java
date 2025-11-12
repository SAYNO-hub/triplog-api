package com.triplog.domain.schedule;

import com.triplog.domain.place.Place;
import com.triplog.domain.place.PlaceRepository;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import com.triplog.domain.wishlist.WishlistItem;
import com.triplog.domain.wishlist.WishlistItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScheduleService {

    private final ScheduleItemRepository scheduleItemRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final TripRepository tripRepository;
    private final PlaceRepository placeRepository;

    public List<ScheduleItem> getScheduleItems(Long tripId, ScheduleItem.VisitStatus status) {
        Trip trip = getTripById(tripId);

        if (status == null) {
            return scheduleItemRepository.findByTripOrderByVisitOrderAsc(trip);
        }

        return scheduleItemRepository.findByTripAndStatus(trip, status);
    }

    @Transactional
    public ScheduleItem addScheduleItem(Long tripId, Long placeId, Integer visitOrder,
                                       LocalTime arrivalTime, Integer durationMinutes,
                                       String aiComment) {
        Trip trip = getTripById(tripId);
        Place place = getPlaceById(placeId);

        if (scheduleItemRepository.existsByTripAndPlace(trip, place)) {
            throw new IllegalArgumentException("Already exists in schedule");
        }

        if (visitOrder == null) {
            Integer maxOrder = scheduleItemRepository.findMaxVisitOrderByTrip(trip).orElse(0);
            visitOrder = maxOrder + 1;
        } else {
            scheduleItemRepository.findByTripAndVisitOrder(trip, visitOrder)
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Order already in use");
                });
        }

        ScheduleItem scheduleItem = ScheduleItem.builder()
            .trip(trip)
            .place(place)
            .visitOrder(visitOrder)
            .arrivalTime(arrivalTime)
            .durationMinutes(durationMinutes)
            .aiComment(aiComment)
            .build();

        ScheduleItem saved = scheduleItemRepository.save(scheduleItem);

        wishlistItemRepository.findByTripAndPlace(trip, place)
            .ifPresent(WishlistItem::markAsScheduled);

        return saved;
    }

    @Transactional
    public List<ScheduleItem> batchAddScheduleItems(Long tripId, List<Map<String, Object>> items) {
        Trip trip = getTripById(tripId);

        List<ScheduleItem> existingItems = scheduleItemRepository.findByTripOrderByVisitOrderAsc(trip);
        scheduleItemRepository.deleteAll(existingItems);

        List<WishlistItem> wishlistItems = wishlistItemRepository.findByTripAndIsScheduled(trip, true);
        wishlistItems.forEach(WishlistItem::unmarkAsScheduled);

        // visitOrder 자동 생성을 위한 카운터
        int[] orderCounter = {1};

        List<ScheduleItem> scheduleItems = items.stream()
            .map(item -> {
                Long placeId = ((Number) item.get("placeId")).longValue();
                // visitOrder가 없으면 자동 생성
                Integer visitOrder = item.containsKey("visitOrder") && item.get("visitOrder") != null ?
                    ((Number) item.get("visitOrder")).intValue() : orderCounter[0]++;
                String arrivalTimeStr = (String) item.get("arrivalTime");
                Integer durationMinutes = item.containsKey("durationMinutes") && item.get("durationMinutes") != null ?
                    ((Number) item.get("durationMinutes")).intValue() : null;
                String aiComment = (String) item.get("aiComment");

                Place place = getPlaceById(placeId);
                LocalTime arrivalTime = arrivalTimeStr != null ? LocalTime.parse(arrivalTimeStr) : null;

                ScheduleItem scheduleItem = ScheduleItem.builder()
                    .trip(trip)
                    .place(place)
                    .visitOrder(visitOrder)
                    .arrivalTime(arrivalTime)
                    .durationMinutes(durationMinutes)
                    .aiComment(aiComment)
                    .build();

                wishlistItemRepository.findByTripAndPlace(trip, place)
                    .ifPresent(WishlistItem::markAsScheduled);

                return scheduleItem;
            })
            .toList();

        return scheduleItemRepository.saveAll(scheduleItems);
    }

    @Transactional
    public ScheduleItem updateScheduleItem(Long scheduleItemId, LocalTime arrivalTime,
                                          Integer durationMinutes, String userMemo) {
        ScheduleItem scheduleItem = getScheduleItemById(scheduleItemId);
        scheduleItem.updateTimeInfo(arrivalTime, durationMinutes);
        scheduleItem.updateMemo(userMemo);
        return scheduleItem;
    }

    @Transactional
    public void reorderScheduleItems(Long tripId, Map<Long, Integer> orderMap) {
        Trip trip = getTripById(tripId);

        orderMap.forEach((scheduleItemId, newOrder) -> {
            ScheduleItem item = getScheduleItemById(scheduleItemId);
            if (!item.getTrip().getId().equals(tripId)) {
                throw new IllegalArgumentException("Item does not belong to this trip");
            }
            item.updateVisitOrder(newOrder);
        });
    }

    @Transactional
    public void removeScheduleItem(Long scheduleItemId) {
        ScheduleItem scheduleItem = getScheduleItemById(scheduleItemId);

        wishlistItemRepository.findByTripAndPlace(scheduleItem.getTrip(), scheduleItem.getPlace())
            .ifPresent(WishlistItem::unmarkAsScheduled);

        scheduleItemRepository.delete(scheduleItem);
    }

    @Transactional
    public ScheduleItem markAsVisited(Long scheduleItemId, Float rating, String memo) {
        ScheduleItem scheduleItem = getScheduleItemById(scheduleItemId);
        scheduleItem.markAsVisited(rating, memo);
        return scheduleItem;
    }

    @Transactional
    public ScheduleItem markAsSkipped(Long scheduleItemId) {
        ScheduleItem scheduleItem = getScheduleItemById(scheduleItemId);
        scheduleItem.markAsSkipped();
        return scheduleItem;
    }

    public Map<String, Object> getScheduleStats(Long tripId) {
        Trip trip = getTripById(tripId);

        Long totalCount = scheduleItemRepository.countByTrip(trip);
        Long visitedCount = (long) scheduleItemRepository.findByTripAndStatus(trip, ScheduleItem.VisitStatus.VISITED).size();
        Long skippedCount = (long) scheduleItemRepository.findByTripAndStatus(trip, ScheduleItem.VisitStatus.SKIPPED).size();
        Long plannedCount = totalCount - visitedCount - skippedCount;

        return Map.of(
            "total", totalCount,
            "visited", visitedCount,
            "skipped", skippedCount,
            "planned", plannedCount
        );
    }

    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("Trip not found: " + tripId));
    }

    private Place getPlaceById(Long placeId) {
        return placeRepository.findById(placeId)
            .orElseThrow(() -> new IllegalArgumentException("Place not found: " + placeId));
    }

    private ScheduleItem getScheduleItemById(Long scheduleItemId) {
        return scheduleItemRepository.findById(scheduleItemId)
            .orElseThrow(() -> new IllegalArgumentException("Schedule not found: " + scheduleItemId));
    }
}
