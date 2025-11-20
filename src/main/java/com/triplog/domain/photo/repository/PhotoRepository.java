package com.triplog.domain.photo.repository;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.tripnote.model.Tripnote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PhotoRepository extends JpaRepository<Photo, Long> {

    List<Photo> findByTripnoteOrderByCreatedAtAsc(Tripnote tripnote);

    Optional<Photo> findFirstByTripnoteAndIsCoverTrueOrderByCreatedAtAsc(Tripnote tripnote);

    int countByTripnote(Tripnote tripnote);

    boolean existsByTripnoteAndIsCoverTrue(Tripnote tripnote);
}