package com.triplog.domain.photo.repository;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.tripnote.model.Tripnote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PhotoRepository extends JpaRepository<Photo, Long> {

    @Query("select max(p.order) from Photo p where p.tripnote = :note")
    Optional<Integer> findMaxOrderByTripnote(@Param("note") Tripnote note);

    List<Photo> findByTripnoteOrderByOrderAsc(Tripnote note);

    List<Photo> findByTripnoteOrderByCreatedAtAsc(Tripnote tripnote);

    Optional<Photo> findFirstByTripnoteAndIsCoverTrue(Tripnote tripnote);
}