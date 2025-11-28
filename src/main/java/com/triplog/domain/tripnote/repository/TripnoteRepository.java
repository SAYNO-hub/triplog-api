package com.triplog.domain.tripnote.repository;

import com.triplog.domain.tripnote.model.Tripnote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

import com.triplog.domain.trip.Trip;

public interface TripnoteRepository extends JpaRepository<Tripnote, Long> {

    void deleteByTrip(Trip trip);

    Page<Tripnote> findByUserId(Long userId, Pageable pageable);

    Optional<Tripnote> findByUserIdAndId(Long userId, Long id);

    @Query("""
        select distinct t
        from Tripnote t
        join ShareLink sl
          on sl.tripnote = t
         and sl.owner = t.user
        where t.user.id = :userId
          and (sl.expiresAt is null or sl.expiresAt > current_timestamp)
    """)
    Page<Tripnote> findSharedByUserId(@Param("userId") Long userId, Pageable pageable);
}