package com.triplog.domain.schedule;

import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduleItemRepository extends JpaRepository<ScheduleItem, Long> {

    List<ScheduleItem> findByTripOrderByDayNumberAscVisitOrderAsc(Trip trip);

    List<ScheduleItem> findByTripAndDayNumberOrderByVisitOrderAsc(Trip trip, Integer dayNumber);

    @Query("SELECT s FROM ScheduleItem s JOIN FETCH s.wishlist w JOIN FETCH w.place " +
           "WHERE s.trip = :trip ORDER BY s.dayNumber ASC, s.visitOrder ASC")
    List<ScheduleItem> findByTripWithDetails(@Param("trip") Trip trip);

    void deleteByTrip(Trip trip);

    long countByTrip(Trip trip);
}
