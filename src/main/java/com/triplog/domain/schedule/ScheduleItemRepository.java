package com.triplog.domain.schedule;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ScheduleItemRepository extends JpaRepository<ScheduleItem, Long> {

    List<ScheduleItem> findByTripOrderByVisitOrderAsc(Trip trip);

    List<ScheduleItem> findByTripAndStatus(Trip trip, ScheduleItem.VisitStatus status);

    Optional<ScheduleItem> findByTripAndPlace(Trip trip, Place place);

    Optional<ScheduleItem> findByTripAndVisitOrder(Trip trip, Integer visitOrder);

    boolean existsByTripAndPlace(Trip trip, Place place);

    Long countByTrip(Trip trip);

    @Query("SELECT MAX(s.visitOrder) FROM ScheduleItem s WHERE s.trip = :trip")
    Optional<Integer> findMaxVisitOrderByTrip(@Param("trip") Trip trip);
}
