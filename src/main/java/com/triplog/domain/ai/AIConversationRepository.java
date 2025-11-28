package com.triplog.domain.ai;

import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AIConversationRepository extends JpaRepository<AIConversation, Long> {

    List<AIConversation> findByTripOrderByCreatedAtDesc(Trip trip);

    Optional<AIConversation> findByTripAndStatus(Trip trip, AIConversation.Status status);

    Optional<AIConversation> findFirstByTripOrderByCreatedAtDesc(Trip trip);

    List<AIConversation> findByTrip(Trip trip);

    void deleteByTrip(Trip trip);
}
