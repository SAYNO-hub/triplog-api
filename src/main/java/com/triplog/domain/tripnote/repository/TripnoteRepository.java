package com.triplog.domain.tripnote.repository;

import com.triplog.domain.tripnote.model.Tripnote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TripnoteRepository extends JpaRepository<Tripnote, Long> {

    Page<Tripnote> findByUserId(Long userId, Pageable pageable);

    Optional<Tripnote> findByUserIdAndId(Long userId, Long id);

    Page<Tripnote> findSharedByUserId(Long userId, Pageable pageable);
}