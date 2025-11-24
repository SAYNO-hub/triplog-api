package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.place.PlaceRepository;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WishlistService {

    private final WishlistItemRepository wishlistItemRepository;
    private final TripRepository tripRepository;
    private final PlaceRepository placeRepository;

    /**
     * 위시리스트 조회
     */
    public List<WishlistItem> getWishlistItems(Long tripId, Boolean isScheduled) {
        Trip trip = getTripById(tripId);

        if (isScheduled == null) {
            return wishlistItemRepository.findByTripOrderByCreatedAtDesc(trip);
        }

        return wishlistItemRepository.findByTripAndIsScheduled(trip, isScheduled);
    }

    /**
     * 위시리스트 추가
     */
    @Transactional
    public WishlistItem addWishlistItem(Long tripId, String kakaoPlaceId, String name, String category,
                                        String address, java.math.BigDecimal lat, java.math.BigDecimal lng, String imageUrl, String phone) {
        Trip trip = getTripById(tripId);

        // Place 찾거나 생성
        Place place = placeRepository.findByExternalPlaceId(kakaoPlaceId)
            .orElseGet(() -> {
                Place newPlace = Place.builder()
                    .externalPlaceId(kakaoPlaceId)
                    .placeName(name)
                    .category(category)
                    .address(address)
                    .latitude(lat)
                    .longitude(lng)
                    .photoUrl(imageUrl)
                    .phone(phone)
                    .build();
                return placeRepository.save(newPlace);
            });

        // 중복 체크
        if (wishlistItemRepository.existsByTripAndPlace(trip, place)) {
            throw new IllegalArgumentException("이미 위시리스트에 있는 장소입니다");
        }

        WishlistItem wishlistItem = WishlistItem.builder()
            .trip(trip)
            .place(place)
            .isAiSuggested(false)
            .isScheduled(false)
            .build();

        return wishlistItemRepository.save(wishlistItem);
    }

    /**
     * 위시리스트 삭제
     */
    @Transactional
    public void removeWishlistItem(Long wishlistItemId) {
        WishlistItem wishlistItem = getWishlistItemById(wishlistItemId);

        // 이미 일정에 추가된 경우 삭제 불가
        if (wishlistItem.getIsScheduled()) {
            throw new IllegalArgumentException("일정에 추가된 장소는 위시리스트에서 삭제할 수 없습니다");
        }

        wishlistItemRepository.delete(wishlistItem);
    }

    /**
     * 메모 수정
     */
    @Transactional
    public WishlistItem updateMemo(Long wishlistItemId, String memo) {
        WishlistItem wishlistItem = getWishlistItemById(wishlistItemId);
        wishlistItem.updateMemo(memo);
        return wishlistItem;
    }

    /**
     * 오늘 포함 선택
     */
    @Transactional
    public WishlistItem selectForToday(Long wishlistItemId) {
        WishlistItem wishlistItem = getWishlistItemById(wishlistItemId);

        // 이미 일정에 추가된 경우 선택 불가
        if (wishlistItem.getIsScheduled()) {
            throw new IllegalArgumentException("이미 일정에 추가된 장소입니다");
        }

        wishlistItem.selectForToday();
        return wishlistItem;
    }

    /**
     * 오늘 포함 선택 해제
     */
    @Transactional
    public WishlistItem unselectForToday(Long wishlistItemId) {
        WishlistItem wishlistItem = getWishlistItemById(wishlistItemId);
        wishlistItem.unselectForToday();
        return wishlistItem;
    }

    /**
     * 위시리스트 상태 변경
     */
    @Transactional
    public WishlistItem updateStatus(Long wishlistItemId, WishlistItem.Status newStatus) {
        WishlistItem wishlistItem = getWishlistItemById(wishlistItemId);

        // 이미 일정에 추가된 경우 ARCHIVED로만 변경 가능
        if (wishlistItem.getIsScheduled() && newStatus != WishlistItem.Status.ARCHIVED) {
            throw new IllegalArgumentException("이미 일정에 추가된 장소는 ARCHIVED로만 변경 가능합니다");
        }

        wishlistItem.updateStatus(newStatus);
        return wishlistItem;
    }

    /**
     * 오늘 일정(TODAY_SCHEDULE) 상태인 항목 조회
     */
    public List<WishlistItem> getTodayScheduleItems(Long tripId) {
        Trip trip = getTripById(tripId);
        return wishlistItemRepository.findByTripAndStatus(trip, WishlistItem.Status.TODAY_SCHEDULE);
    }

    /**
     * 특정 상태의 위시리스트 조회
     */
    public List<WishlistItem> getWishlistItemsByStatus(Long tripId, WishlistItem.Status status) {
        Trip trip = getTripById(tripId);
        return wishlistItemRepository.findByTripAndStatusOrderByCreatedAtDesc(trip, status);
    }

    /**
     * 위시리스트 통계
     */
    public Map<String, Object> getWishlistStats(Long tripId) {
        Trip trip = getTripById(tripId);

        Long totalCount = wishlistItemRepository.countByTrip(trip);
        Long scheduledCount = (long) wishlistItemRepository.findByTripAndIsScheduled(trip, true).size();
        Long unscheduledCount = totalCount - scheduledCount;

        return Map.of(
            "total", totalCount,
            "scheduled", scheduledCount,
            "unscheduled", unscheduledCount
        );
    }

    // Helper methods

    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }

    private Place getPlaceById(Long placeId) {
        return placeRepository.findById(placeId)
            .orElseThrow(() -> new IllegalArgumentException("장소를 찾을 수 없습니다: " + placeId));
    }

    private WishlistItem getWishlistItemById(Long wishlistItemId) {
        return wishlistItemRepository.findById(wishlistItemId)
            .orElseThrow(() -> new IllegalArgumentException("위시리스트 항목을 찾을 수 없습니다: " + wishlistItemId));
    }
}
