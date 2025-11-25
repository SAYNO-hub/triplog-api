package com.triplog.domain.share.repository;

import com.triplog.domain.share.model.ShareLink;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShareLinkRepository extends JpaRepository<ShareLink, Long> {

    Optional<ShareLink> findByShareLinkIdAndOwnerId(String shareLinkId, Long ownerId);

    Optional<ShareLink> findByShareToken(String shareToken);

    // 트립노트 + 소유자 기준으로 최신순 조회
    List<ShareLink> findByTripnoteAndOwnerOrderByCreatedAtDesc(Tripnote tripnote, User owner);

    void deleteByTripnote(Tripnote tripnote);
}