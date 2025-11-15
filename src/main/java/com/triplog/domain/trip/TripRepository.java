package com.triplog.domain.trip;

import com.triplog.domain.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {

    Page<Trip> findByUser(User user, Pageable pageable);

    Page<Trip> findByUserAndStatus(User user, Trip.Status status, Pageable pageable);

    Optional<Trip> findByIdAndUser(Long id, User user);

    boolean existsByIdAndUser(Long id, User user);
}
