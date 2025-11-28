package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    List<WishlistItem> findByTripOrderByCreatedAtDesc(Trip trip);

    List<WishlistItem> findByTripAndIsScheduled(Trip trip, Boolean isScheduled);

    /**
     * 특정 상태의 위시리스트 조회
     */
    List<WishlistItem> findByTripAndStatus(Trip trip, WishlistItem.Status status);

    /**
     * 특정 상태의 위시리스트 조회 (생성일 역순)
     */
    List<WishlistItem> findByTripAndStatusOrderByCreatedAtDesc(Trip trip, WishlistItem.Status status);

    /**
     * 여러 상태의 위시리스트 조회
     * 예: TODAY_SCHEDULE과 BOOKMARKED 상태 모두 조회
     */
    List<WishlistItem> findByTripAndStatusIn(Trip trip, List<WishlistItem.Status> statuses);

    /**
     * 특정 상태의 위시리스트 개수
     */
    Long countByTripAndStatus(Trip trip, WishlistItem.Status status);

    Optional<WishlistItem> findByTripAndPlace(Trip trip, Place place);

    boolean existsByTripAndPlace(Trip trip, Place place);

    Long countByTrip(Trip trip);

    void deleteByTrip(Trip trip);
}
