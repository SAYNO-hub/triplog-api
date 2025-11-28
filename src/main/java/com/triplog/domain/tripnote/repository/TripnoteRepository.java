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
        where t.user.id = :userId
          and exists (
            select 1
            from ShareLink sl
            where sl.tripnote = t
              and sl.owner = t.user
        )
    """)
    Page<Tripnote> findSharedByUserId(@Param("userId") Long userId, Pageable pageable);
}