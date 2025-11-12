package com.triplog.domain.photo;

import com.triplog.domain.trip.Trip;
import com.triplog.domain.schedule.ScheduleItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PhotoRepository extends JpaRepository<Photo, Long> {

    Page<Photo> findByTrip(Trip trip, Pageable pageable);

    List<Photo> findByScheduleItem(ScheduleItem scheduleItem);

    long countByTrip(Trip trip);
}
