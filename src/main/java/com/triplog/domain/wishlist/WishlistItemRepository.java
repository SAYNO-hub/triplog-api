package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    List<WishlistItem> findByTripOrderByCreatedAtDesc(Trip trip);

    List<WishlistItem> findByTripAndIsScheduled(Trip trip, Boolean isScheduled);

    List<WishlistItem> findByTripAndIsSelectedForToday(Trip trip, Boolean isSelectedForToday);

    Optional<WishlistItem> findByTripAndPlace(Trip trip, Place place);

    boolean existsByTripAndPlace(Trip trip, Place place);

    Long countByTrip(Trip trip);
}
