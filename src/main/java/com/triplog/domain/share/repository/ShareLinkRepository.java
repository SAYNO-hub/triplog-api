package com.triplog.domain.share.repository;

import com.triplog.domain.share.model.ShareLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShareLinkRepository extends JpaRepository<ShareLink, Long> {

    Optional<ShareLink> findByShareLinkIdAndOwnerId(String shareLinkId, Long ownerId);

    Optional<ShareLink> findByShareToken(String shareToken);

    boolean existsByTripnoteIdAndOwnerId(Long tripnoteId, Long ownerId);
}