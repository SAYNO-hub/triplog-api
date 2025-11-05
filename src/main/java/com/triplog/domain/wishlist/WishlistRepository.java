package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WishlistRepository extends JpaRepository<Wishlist, Long> {

    List<Wishlist> findByTrip(Trip trip);

    List<Wishlist> findByTripAndVisitStatus(Trip trip, Wishlist.VisitStatus visitStatus);

    Optional<Wishlist> findByTripAndPlace(Trip trip, Place place);

    boolean existsByTripAndPlace(Trip trip, Place place);

    @Query("SELECT w FROM Wishlist w JOIN FETCH w.place WHERE w.trip = :trip")
    List<Wishlist> findByTripWithPlace(@Param("trip") Trip trip);

    @Query("SELECT w FROM Wishlist w JOIN FETCH w.place " +
           "WHERE w.trip = :trip AND w.visitStatus = :status")
    List<Wishlist> findByTripAndVisitStatusWithPlace(
        @Param("trip") Trip trip,
        @Param("status") Wishlist.VisitStatus status
    );

    // AI 추천 위시리스트 조회
    List<Wishlist> findByTripAndIsAiSuggested(Trip trip, Boolean isAiSuggested);

    // 사용자가 저장한 위시리스트 조회
    @Query("SELECT w FROM Wishlist w WHERE w.trip = :trip " +
           "AND (w.isAiSuggested = false OR w.isUserSaved = true)")
    List<Wishlist> findUserSavedWishlists(@Param("trip") Trip trip);

    long countByTrip(Trip trip);

    long countByTripAndVisitStatus(Trip trip, Wishlist.VisitStatus visitStatus);
}
